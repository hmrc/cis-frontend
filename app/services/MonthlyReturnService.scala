/*
 * Copyright 2025 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package services

import play.api.Logging
import connectors.ConstructionIndustrySchemeConnector
import models.ReturnType.{MonthlyAmendedNilReturn, MonthlyAmendedStandardReturn, MonthlyNilReturn, MonthlyStandardReturn}
import repositories.SessionRepository
import models.amend.AmendmentDetails
import models.monthlyreturns.*
import models.agent.ClientListStatus
import pages.amend.AmendmentDetailsPage
import pages.monthlyreturns.*
import models.{ReturnType, UserAnswers}
import models.agent.AgentClientData
import pages.submission.*
import play.api.libs.json.*
import models.requests.{GetMonthlyReturnCompleteRequest, GetMonthlyReturnForEditRequest}
import pages.QuestionPage
import pages.agent.AgentClientDataPage
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import utils.Normalise.nonBlank
import utils.UserAnswerUtils.clearMonthlyReturnJourney
import utils.Utils.toBigDecimal
import viewmodels.SelectSubcontractorsViewModel

import java.time.{LocalDate, YearMonth}
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

final case class ContinueAmendJourneyResult(
  userAnswers: UserAnswers,
  hasSubcontractors: Boolean,
  isNilReturn: Boolean
)

@Singleton
class MonthlyReturnService @Inject() (
  cisConnector: ConstructionIndustrySchemeConnector,
  sessionRepository: SessionRepository
)(implicit ec: ExecutionContext)
    extends Logging {

  def resolveAndStoreCisId(ua: UserAnswers, isAgent: Boolean)(implicit
    hc: HeaderCarrier
  ): Future[(String, UserAnswers)] =
    ua.get(CisIdPage) match {
      case Some(cisId) => Future.successful((cisId, ua))

      case None if isAgent =>
        Future.failed(new RuntimeException("Missing cisId for agent journey"))

      case None =>
        logger.info("[resolveAndStoreCisId] cache-miss: fetching CIS taxpayer from backend")
        cisConnector.getCisTaxpayer().flatMap { tp =>
          logger.info("[resolveAndStoreCisId] CIS taxpayer fetched successfully")
          val cisId = tp.uniqueId.trim
          if (cisId.isEmpty) {
            Future.failed(new RuntimeException("Empty cisId (uniqueId) returned from /cis/taxpayer"))
          } else {
            val contractorName = tp.schemeName.getOrElse("")
            for {
              updatedUaWithCisId      <- Future.fromTry(ua.set(CisIdPage, cisId))
              updatedUaWithContractor <- Future.fromTry(updatedUaWithCisId.set(ContractorNamePage, contractorName))
              _                       <- sessionRepository.set(updatedUaWithContractor)
            } yield (cisId, updatedUaWithContractor)
          }
        }
    }

  def startClientListRetrieval(using HeaderCarrier): Future[ClientListStatus] =
    cisConnector.startClientList
      .map(_.result)

  def retrieveAllMonthlyReturns(cisId: String)(implicit hc: HeaderCarrier): Future[MonthlyReturnResponse] =
    cisConnector.retrieveMonthlyReturns(cisId)

  def retrieveMonthlyReturnForEditDetails(
    monthlyReturnRequest: GetMonthlyReturnForEditRequest
  )(implicit
    hc: HeaderCarrier
  ): Future[GetAllMonthlyReturnDetailsResponse] =
    cisConnector.retrieveMonthlyReturnForEditDetails(monthlyReturnRequest)

  def getMonthlyReturnComplete(
    request: GetMonthlyReturnCompleteRequest
  )(implicit hc: HeaderCarrier): Future[GetAllMonthlyReturnDetailsResponse] =
    cisConnector.getMonthlyReturnComplete(request)

  def isEditable(cisId: String, taxMonth: Int, taxYear: Int, isAmendment: Boolean)(implicit
    hc: HeaderCarrier
  ): Future[Boolean] =
    retrieveMonthlyReturnForEditDetails(GetMonthlyReturnForEditRequest(cisId, taxMonth, taxYear, isAmendment))
      .map(_.monthlyReturn.headOption.flatMap(_.status) match {
        case Some("STARTED" | "VALIDATED") => true
        case _                             => false
      })
      .recover {
        // No monthly return exists for this cisId/month/year/amendment (stale session, already deleted or submitted)
        case e: UpstreamErrorResponse if e.statusCode == 404 =>
          logger.warn(
            s"[MonthlyReturnService][isEditable] monthly return not found, cisId=$cisId, taxMonth=$taxMonth, taxYear=$taxYear, isAmendment=$isAmendment; treating as not editable"
          )
          false
      }

  def getSchemeEmail(cisId: String)(implicit hc: HeaderCarrier): Future[Option[String]] =
    cisConnector.getSchemeEmail(cisId)

  def isDuplicate(cisId: String, year: Int, month: Int)(implicit hc: HeaderCarrier): Future[Boolean] =
    retrieveAllMonthlyReturns(cisId).map { res =>
      res.monthlyReturnList.exists(mr => mr.taxYear == year && mr.taxMonth == month)
    }

  def hasClient(taxOfficenumber: String, taxOfficeReference: String)(implicit hc: HeaderCarrier): Future[Boolean] =
    cisConnector.hasClient(taxOfficenumber, taxOfficeReference)

  def getAgentClient(
    userId: String
  )(implicit hc: HeaderCarrier, ec: ExecutionContext): Future[Option[AgentClientData]] =
    cisConnector.getAgentClient(userId).map {
      case Some(jsValue) =>
        jsValue.validate[AgentClientData] match {
          case JsSuccess(agentClientData, _) => Some(agentClientData)
          case JsError(_)                    => None
        }
      case None          => None
    }

  def createNilMonthlyReturn(userAnswers: UserAnswers)(implicit hc: HeaderCarrier): Future[UserAnswers] = {
    logger.info("[MonthlyReturnService] Starting FormP monthly nil return creation process")

    for {
      cisId         <- getCisId(userAnswers)
      year          <- getTaxYear(userAnswers)
      month         <- getTaxMonth(userAnswers)
      infoCorrect   <- getInfoCorrectOrDefault(userAnswers)
      nilNoPayments <- getNilNoPaymentsOrDefault(userAnswers)
      resp          <- callBackendToCreate(cisId, year, month, infoCorrect, nilNoPayments)
      saved         <- persistStatus(userAnswers, resp.status)
    } yield saved
  }

  // DTR-9431 overloaded method to support subjourney id for nil return creation
  def createNilMonthlyReturn(userAnswers: UserAnswers, cisId: String, id: String)(implicit
    hc: HeaderCarrier
  ): Future[UserAnswers] = {
    logger.info("[MonthlyReturnService] Starting FormP monthly nil return creation process")

    userAnswers.get(DateConfirmPaymentsPage(id)) match {
      case Some(date) =>
        val infoCorrect   =
          if (userAnswers.get(DeclarationPage(id)).exists(_.contains(Declaration.Confirmed))) "Y" else "N"
        val nilNoPayments = if (userAnswers.get(SubmitInactivityRequestPage(id)).contains(true)) "Y" else "N"

        for {
          resp  <- callBackendToCreate(cisId, date.getYear, date.getMonthValue, infoCorrect, nilNoPayments)
          saved <- persistStatus(userAnswers, resp.status, id)
        } yield saved

      case None =>
        Future.failed(new RuntimeException("Date confirm nil payments not found in subjourney"))
    }
  }

  def updateMonthlyReturn(request: UpdateMonthlyReturnRequest)(implicit hc: HeaderCarrier): Future[Unit] =
    cisConnector.updateMonthlyReturn(request)

  def createMonthlyReturn(request: MonthlyReturnRequest)(implicit hc: HeaderCarrier): Future[Unit] =
    cisConnector.createMonthlyReturn(request)

  def updateMonthlyReturnItem(request: UpdateMonthlyReturnItemRequest)(implicit hc: HeaderCarrier): Future[Unit] =
    cisConnector.updateMonthlyReturnItem(request)

  def syncMonthlyReturnItems(
    ua: UserAnswers,
    selectedSubcontractorIds: Seq[Long]
  )(implicit hc: HeaderCarrier): Future[Unit] =
    cisConnector.syncMonthlyReturnItems(SelectedSubcontractorsRequest.from(ua, selectedSubcontractorIds))

  // Multi-tab: Sync monthly return items for the selected ID-scoped journey.
  def syncMonthlyReturnItems(
    ua: UserAnswers,
    selectedSubcontractorIds: Seq[Long],
    cisId: String,
    id: String
  )(implicit hc: HeaderCarrier): Future[Unit] =
    cisConnector.syncMonthlyReturnItems(
      SelectedSubcontractorsRequest.from(ua, selectedSubcontractorIds, cisId, id)
    )

  def deleteMonthlyReturnItem(payload: DeleteMonthlyReturnItemRequest)(implicit hc: HeaderCarrier): Future[Unit] =
    cisConnector.deleteMonthlyReturnItem(payload)

  def storeAndSyncSelectedSubcontractors(
    ua: UserAnswers,
    selected: Seq[SelectSubcontractorsViewModel],
    originalSubcontractorCount: Int
  )(implicit hc: HeaderCarrier): Future[UserAnswers] = {
    val selectedIds: Seq[Long]         = selected.map(_.id)
    val existingSelectedSubcontractors =
      ua.get(SelectedSubcontractorPage.all).getOrElse(Map.empty)
    val cleared: Try[UserAnswers]      = ua.remove(SelectedSubcontractorPage.all)
    val updatedTry: Try[UserAnswers]   =
      selected.zipWithIndex
        .foldLeft(cleared) { case (uaTry, (vm, index)) =>
          uaTry.flatMap { answers =>
            val existing = existingSelectedSubcontractors.values.find(_.id == vm.id)
            answers.set(
              SelectedSubcontractorPage(index + 1),
              SelectedSubcontractor(
                vm.id,
                vm.name,
                existing.flatMap(_.totalPaymentsMade),
                existing.flatMap(_.costOfMaterials),
                existing.flatMap(_.totalTaxDeducted),
                verificationNumber = nonBlank(vm.verificationNumber)
              )
            )
          }
        }
        .flatMap(_.remove(VerifySubcontractorsPage))
        .flatMap(_.set(OriginalSubcontractorCountPage, originalSubcontractorCount))

    Future
      .fromTry(updatedTry)
      .flatMap { updatedUa =>
        sessionRepository.set(updatedUa).flatMap {
          case false =>
            Future.failed(new RuntimeException("Failed to persist selected subcontractors in session"))
          case true  =>
            syncMonthlyReturnItems(updatedUa, selectedIds).map(_ => updatedUa)
        }
      }
  }

  // Multi-tab: Store and sync selected subcontractors for the ID-scoped journey.
  def storeAndSyncSelectedSubcontractors(
    ua: UserAnswers,
    selected: Seq[SelectSubcontractorsViewModel],
    originalSubcontractorCount: Int,
    cisId: String,
    id: String
  )(implicit hc: HeaderCarrier): Future[UserAnswers] = {
    val selectedIds: Seq[Long]         = selected.map(_.id)
    val existingSelectedSubcontractors = ua.get(SelectedSubcontractorPage.all(id)).getOrElse(Map.empty)
    val cleared: Try[UserAnswers]      = ua.remove(SelectedSubcontractorPage.all(id))
    val updatedTry: Try[UserAnswers]   =
      selected.zipWithIndex
        .foldLeft(cleared) { case (uaTry, (vm, index)) =>
          uaTry.flatMap { answers =>
            val existing = existingSelectedSubcontractors.values.find(_.id == vm.id)
            answers.set(
              SelectedSubcontractorForFlowPage(id, index + 1),
              SelectedSubcontractor(
                vm.id,
                vm.name,
                existing.flatMap(_.totalPaymentsMade),
                existing.flatMap(_.costOfMaterials),
                existing.flatMap(_.totalTaxDeducted),
                verificationNumber = nonBlank(vm.verificationNumber)
              )
            )
          }
        }
        .flatMap(_.remove(VerifySubcontractorsPage(id)))
        .flatMap(_.set(OriginalSubcontractorCountPage(id), originalSubcontractorCount))

    Future
      .fromTry(updatedTry)
      .flatMap { updatedUa =>
        sessionRepository.set(updatedUa).flatMap {
          case false =>
            Future.failed(new RuntimeException("Failed to persist selected subcontractors in session"))
          case true  =>
            syncMonthlyReturnItems(updatedUa, selectedIds, cisId, id).map(_ => updatedUa)
        }
      }
  }

  def completeSubmissionJourney(userAnswers: UserAnswers)(implicit hc: HeaderCarrier): Future[Unit] = {
    val updatedTry =
      userAnswers.get(DateConfirmPaymentsPage) match {
        case Some(periodEnd) =>
          userAnswers.set(
            SubmissionJourneyCompletedPage(YearMonth.from(periodEnd).toString),
            true
          )

        case None =>
          scala.util.Failure(new RuntimeException("dateConfirmPayments missing"))
      }

    updatedTry match {
      case scala.util.Success(updatedAnswers) =>
        sessionRepository.set(updatedAnswers).map(_ => ())

      case scala.util.Failure(ex) =>
        logger.warn(
          s"[MonthlyReturnService][completeSubmissionJourney] - dateConfirmPayments missing or set failed: ${ex.getMessage}"
        )
        Future.unit
    }
  }

  // Multi-tab: Complete the ID-scoped submission journey.
  def completeSubmissionJourney(userAnswers: UserAnswers, id: String)(implicit hc: HeaderCarrier): Future[Unit] =
    // Reload latest UserAnswers before marking the journey complete.
    saveLatestUserAnswers(userAnswers) { latestUa =>
      val updatedTry =
        latestUa.get(DateConfirmPaymentsPage(id)) match {
          case Some(periodEnd) =>
            latestUa.set(SubmissionJourneyCompletedForFlowPage(id, YearMonth.from(periodEnd).toString), true)
          case None            =>
            Failure(new RuntimeException("dateConfirmPayments missing"))
        }

      updatedTry match {
        case Success(updatedAnswers) =>
          Success(updatedAnswers)
        case Failure(exception)      =>
          logger.warn(
            s"[MonthlyReturnService][completeSubmissionJourney] Failed to complete submission journey: ${exception.getMessage}"
          )
          Failure(exception)
      }
    }.map(_ => ())

  def clearSubmissionJourney(userAnswers: UserAnswers): Future[Unit] =
    Future
      .fromTry(userAnswers.clearMonthlyReturnJourney)
      .flatMap { clearedAnswers =>
        sessionRepository.set(clearedAnswers).flatMap {
          case true =>
            Future.unit

          case false =>
            Future.failed(
              new RuntimeException("Failed to persist cleared monthly return journey")
            )
        }
      }

  // Multi-tab: Clear the ID-scoped monthly return journey.
  def clearSubmissionJourney(userAnswers: UserAnswers, id: String): Future[Unit] =
    Future
      .fromTry(userAnswers.clearMonthlyReturnJourney(id))
      .flatMap { clearedAnswers =>
        sessionRepository.set(clearedAnswers).flatMap {
          case true =>
            Future.unit

          case false =>
            Future.failed(
              new RuntimeException("Failed to persist cleared monthly return journey")
            )
        }
      }

  def populateUserAnswersForContinueJourney(
    ua: UserAnswers,
    editRequest: GetMonthlyReturnForEditRequest
  )(implicit hc: HeaderCarrier): Future[Either[String, UserAnswers]] =
    retrieveMonthlyReturnForEditDetails(editRequest).map { response =>
      val contractorName = response.scheme.headOption.flatMap(_.name).map(_.trim).filter(_.nonEmpty)

      for {
        monthlyReturn <- response.monthlyReturn.headOption.toRight("Missing monthly return")
        updatedUa     <- populateContinueJourneyAnswers(
                           ua = ua,
                           instanceId = editRequest.instanceId,
                           monthlyReturn = monthlyReturn,
                           monthlyReturnItems = response.monthlyReturnItems,
                           subcontractors = response.subcontractors,
                           submissions = response.submission,
                           contractorName = contractorName
                         )
      } yield updatedUa
    }

  def populateUserAnswersForContinueJourney(
    ua: UserAnswers,
    id: String,
    editRequest: GetMonthlyReturnForEditRequest
  )(implicit hc: HeaderCarrier): Future[Either[String, UserAnswers]] =
    retrieveMonthlyReturnForEditDetails(editRequest).map { response =>
      val contractorName = response.scheme.headOption.flatMap(_.name).map(_.trim).filter(_.nonEmpty)

      for {
        monthlyReturn <- response.monthlyReturn.headOption.toRight("Missing monthly return")
        updatedUa     <- populateContinueJourneyAnswers(
                           ua = ua,
                           id = id,
                           instanceId = editRequest.instanceId,
                           monthlyReturn = monthlyReturn,
                           monthlyReturnItems = response.monthlyReturnItems,
                           subcontractors = response.subcontractors,
                           submissions = response.submission,
                           contractorName = contractorName
                         )
      } yield updatedUa
    }

  def populateUserAnswersForContinueAmendJourney(
    ua: UserAnswers,
    editRequest: GetMonthlyReturnForEditRequest
  )(implicit hc: HeaderCarrier): Future[Either[String, ContinueAmendJourneyResult]] =
    retrieveMonthlyReturnForEditDetails(editRequest).map { response =>
      for {
        monthlyReturn <- response.monthlyReturn.headOption.toRight("Missing monthly return")
        updatedUa     <- populateContinueAmendJourneyAnswers(
                           ua = ua,
                           editRequest = editRequest,
                           response = response,
                           monthlyReturn = monthlyReturn
                         )
      } yield updatedUa
    }

  def populateUserAnswersForContinueAmendJourney(
    ua: UserAnswers,
    id: String,
    editRequest: GetMonthlyReturnForEditRequest
  )(implicit hc: HeaderCarrier): Future[Either[String, ContinueAmendJourneyResult]] =
    retrieveMonthlyReturnForEditDetails(editRequest).map { response =>
      for {
        monthlyReturn <- response.monthlyReturn.headOption.toRight("Missing monthly return")
        updatedUa     <- populateContinueAmendJourneyAnswers(
                           ua = ua,
                           id = id,
                           editRequest = editRequest,
                           response = response,
                           monthlyReturn = monthlyReturn
                         )
      } yield updatedUa
    }

  private def populateContinueAmendJourneyAnswers(
    ua: UserAnswers,
    editRequest: GetMonthlyReturnForEditRequest,
    response: GetAllMonthlyReturnDetailsResponse,
    monthlyReturn: MonthlyReturn
  ): Either[String, ContinueAmendJourneyResult] =
    monthlyReturn.nilReturnIndicator match {
      case Some("Y") =>
        buildContinueAmendJourneyAnswers(
          ua = ua,
          editRequest = editRequest,
          response = response,
          isNilReturn = true,
          returnType = MonthlyAmendedNilReturn
        )
      case Some("N") =>
        buildContinueAmendJourneyAnswers(
          ua = ua,
          editRequest = editRequest,
          response = response,
          isNilReturn = false,
          returnType = MonthlyAmendedStandardReturn
        )
      case _         =>
        Left("Missing nil return indicator")
    }

  // Multi-tab: Apply updates to the latest UserAnswers before saving.
  private def saveLatestUserAnswers(userAnswers: UserAnswers)(
    update: UserAnswers => Try[UserAnswers]
  ): Future[UserAnswers] =
    sessionRepository.get(userAnswers.id).flatMap {
      case Some(latestUa) =>
        Future.fromTry(update(latestUa)).flatMap { updatedUa =>
          sessionRepository.set(updatedUa).flatMap {
            case true  => Future.successful(updatedUa)
            case false => Future.failed(new IllegalStateException("Failed to persist updated UserAnswers"))
          }
        }
      case None           =>
        Future.failed(new IllegalStateException("UserAnswers not found in session"))
    }

  private def populateContinueAmendJourneyAnswers(
    ua: UserAnswers,
    id: String,
    editRequest: GetMonthlyReturnForEditRequest,
    response: GetAllMonthlyReturnDetailsResponse,
    monthlyReturn: MonthlyReturn
  ): Either[String, ContinueAmendJourneyResult] =
    monthlyReturn.nilReturnIndicator match {
      case Some("Y") =>
        buildContinueAmendJourneyAnswers(
          ua = ua,
          id = id,
          editRequest = editRequest,
          response = response,
          isNilReturn = true,
          returnType = MonthlyAmendedNilReturn
        )
      case Some("N") =>
        buildContinueAmendJourneyAnswers(
          ua = ua,
          id = id,
          editRequest = editRequest,
          response = response,
          isNilReturn = false,
          returnType = MonthlyAmendedStandardReturn
        )
      case _         =>
        Left("Missing nil return indicator")
    }

  private def buildContinueAmendJourneyAnswers(
    ua: UserAnswers,
    editRequest: GetMonthlyReturnForEditRequest,
    response: GetAllMonthlyReturnDetailsResponse,
    isNilReturn: Boolean,
    returnType: ReturnType
  ): Either[String, ContinueAmendJourneyResult] = {
    val emailRecipient   = response.submission.headOption.flatMap(_.emailRecipient)
    val existingSubId    = response.submission.headOption.map(_.submissionId)
    val contractorName   = response.scheme.headOption.flatMap(_.name).getOrElse("")
    val amendmentDetails = AmendmentDetails(
      instanceId = editRequest.instanceId,
      taxYear = editRequest.taxYear,
      taxMonth = editRequest.taxMonth,
      contractorName = contractorName,
      originalReturnType = returnType,
      acceptedTime = response.submission.headOption.flatMap(_.acceptedTime)
    )

    val preselectedSubcontractors: Map[Int, SelectedSubcontractor] =
      response.subcontractors
        .flatMap { sub =>
          response.monthlyReturnItems
            .find(item => item.itemResourceReference == sub.subbieResourceRef)
            .map { item =>
              SelectedSubcontractor(
                id = sub.subcontractorId,
                name = SubcontractorService.resolveDisplayName(sub).getOrElse("No name provided"),
                totalPaymentsMade = toBigDecimal(item.totalPayments),
                costOfMaterials = toBigDecimal(item.costOfMaterials),
                totalTaxDeducted = toBigDecimal(item.totalDeducted),
                verificationNumber = nonBlank(item.verificationNumber).orElse(nonBlank(sub.verificationNumber))
              )
            }
        }
        .zipWithIndex
        .map { case (sub, idx) => (idx + 1, sub) }
        .toMap

    for {
      ua1  <- setOrError(ua, CisIdPage, editRequest.instanceId)
      ua2  <- setOrError(ua1, ContractorNamePage, contractorName)
      ua3  <- setOrError(ua2, ReturnTypePage, returnType)
      ua4  <- setOrError(
                ua3,
                DateConfirmPaymentsPage,
                LocalDate.of(editRequest.taxYear, editRequest.taxMonth, 5)
              )
      ua5  <- setOrError(ua4, AmendmentDetailsPage, amendmentDetails)
      ua6  <- setOrError(ua5, SelectedSubcontractorPage.all, preselectedSubcontractors)
      ua7  <- existingSubId match {
                case Some(id) => setOrError(ua6, ResubmissionIdPage, id)
                case None     => Right(ua6)
              }
      ua8  <- setOrError(ua7, ConfirmationByEmailPage, emailRecipient.exists(_.nonEmpty))
      ua9  <- if (!isNilReturn) {
                setOrError(ua8, OriginalSubcontractorCountPage, response.subcontractors.size)
              } else {
                Right(ua8)
              }
      ua10 <- emailRecipient.filter(_.nonEmpty) match {
                case Some(email) => setOrError(ua9, EnterYourEmailAddressPage, email)
                case None        => Right(ua9)
              }
    } yield ContinueAmendJourneyResult(
      userAnswers = ua10,
      hasSubcontractors = preselectedSubcontractors.nonEmpty,
      isNilReturn = isNilReturn
    )
  }

  private def buildContinueAmendJourneyAnswers(
    ua: UserAnswers,
    id: String,
    editRequest: GetMonthlyReturnForEditRequest,
    response: GetAllMonthlyReturnDetailsResponse,
    isNilReturn: Boolean,
    returnType: ReturnType
  ): Either[String, ContinueAmendJourneyResult] = {
    val emailRecipient   = response.submission.headOption.flatMap(_.emailRecipient)
    val existingSubId    = response.submission.headOption.map(_.submissionId)
    val contractorName   = response.scheme.headOption.flatMap(_.name).getOrElse("")
    val amendmentDetails = AmendmentDetails(
      instanceId = editRequest.instanceId,
      taxYear = editRequest.taxYear,
      taxMonth = editRequest.taxMonth,
      contractorName = contractorName,
      originalReturnType = returnType,
      acceptedTime = response.submission.headOption.flatMap(_.acceptedTime)
    )

    val preselectedSubcontractors: Map[Int, SelectedSubcontractor] =
      response.subcontractors
        .flatMap { sub =>
          response.monthlyReturnItems
            .find(item => item.itemResourceReference == sub.subbieResourceRef)
            .map { item =>
              SelectedSubcontractor(
                id = sub.subcontractorId,
                name = sub.displayName.getOrElse("No name provided"),
                totalPaymentsMade = toBigDecimal(item.totalPayments),
                costOfMaterials = toBigDecimal(item.costOfMaterials),
                totalTaxDeducted = toBigDecimal(item.totalDeducted),
                verificationNumber = nonBlank(item.verificationNumber).orElse(nonBlank(sub.verificationNumber))
              )
            }
        }
        .zipWithIndex
        .map { case (sub, idx) => (idx + 1, sub) }
        .toMap

    for {
      ua1  <- setOrError(ua, CisIdPage(id), editRequest.instanceId)
      ua2  <- setOrError(ua1, ContractorNamePage(id), contractorName)
      ua3  <- setOrError(ua2, ReturnTypePage(id), returnType)
      ua4  <- setOrError(
                ua3,
                DateConfirmPaymentsPage(id),
                LocalDate.of(editRequest.taxYear, editRequest.taxMonth, 5)
              )
      ua5  <- setOrError(ua4, AmendmentDetailsPage(id), amendmentDetails)
      ua6  <- setOrError(ua5, SelectedSubcontractorPage.all(id), preselectedSubcontractors)
      ua7  <- existingSubId match {
                case Some(subId) => setOrError(ua6, ResubmissionIdPage(id), subId) // renamed from `id`: see below
                case None        => Right(ua6)
              }
      ua8  <- setOrError(ua7, ConfirmationByEmailPage(id), emailRecipient.exists(_.nonEmpty))
      ua9  <- if (!isNilReturn) {
                setOrError(ua8, OriginalSubcontractorCountPage(id), response.subcontractors.size)
              } else {
                Right(ua8)
              }
      ua10 <- emailRecipient.filter(_.nonEmpty) match {
                case Some(email) => setOrError(ua9, EnterYourEmailAddressPage(id), email)
                case None        => Right(ua9)
              }
    } yield ContinueAmendJourneyResult(
      userAnswers = ua10,
      hasSubcontractors = preselectedSubcontractors.nonEmpty,
      isNilReturn = isNilReturn
    )
  }

  def populateAgentClientDataIfRequired(
    ua: UserAnswers,
    userId: String,
    isAgent: Boolean
  )(implicit hc: HeaderCarrier): Future[UserAnswers] =
    if (!isAgent) {
      Future.successful(ua)
    } else {
      getAgentClient(userId).flatMap {
        case Some(agentData) =>
          hasClient(agentData.taxOfficeNumber, agentData.taxOfficeReference).flatMap {
            case true =>
              Future.fromTry(ua.set(AgentClientDataPage, agentData))

            case false =>
              Future.failed(new RuntimeException("Agent no longer authorised for client"))
          }

        case None =>
          Future.failed(new RuntimeException("Agent data not found"))
      }
    }

  private def populateContinueJourneyAnswers(
    ua: UserAnswers,
    instanceId: String,
    monthlyReturn: MonthlyReturn,
    monthlyReturnItems: Seq[MonthlyReturnItem],
    subcontractors: Seq[Subcontractor],
    submissions: Seq[Submission],
    contractorName: Option[String]
  ): Either[String, UserAnswers] = {
    val resubmissionId = submissions.headOption.map(_.submissionId)

    monthlyReturn.nilReturnIndicator match {
      case Some("Y") =>
        populateNilReturnAnswers(
          ua = ua,
          instanceId = instanceId,
          monthlyReturn = monthlyReturn,
          resubmissionId = resubmissionId,
          contractorName = contractorName
        )

      case Some("N") =>
        populateStandardReturnAnswers(
          ua = ua,
          instanceId = instanceId,
          monthlyReturn = monthlyReturn,
          monthlyReturnItems = monthlyReturnItems,
          subcontractors = subcontractors,
          resubmissionId = resubmissionId,
          contractorName = contractorName
        )

      case _ =>
        Left("Missing nil return indicator")
    }
  }

  // DTR-9475: copy of populateContinueJourneyAnswers writing under the sub-journey id.
  private def populateContinueJourneyAnswers(
    ua: UserAnswers,
    id: String,
    instanceId: String,
    monthlyReturn: MonthlyReturn,
    monthlyReturnItems: Seq[MonthlyReturnItem],
    subcontractors: Seq[Subcontractor],
    submissions: Seq[Submission],
    contractorName: Option[String]
  ): Either[String, UserAnswers] = {
    val resubmissionId = submissions.headOption.map(_.submissionId)

    monthlyReturn.nilReturnIndicator match {
      case Some("Y") =>
        populateNilReturnAnswers(
          ua = ua,
          id = id,
          instanceId = instanceId,
          monthlyReturn = monthlyReturn,
          resubmissionId = resubmissionId,
          contractorName = contractorName
        )

      case Some("N") =>
        populateStandardReturnAnswers(
          ua = ua,
          id = id,
          instanceId = instanceId,
          monthlyReturn = monthlyReturn,
          monthlyReturnItems = monthlyReturnItems,
          subcontractors = subcontractors,
          resubmissionId = resubmissionId,
          contractorName = contractorName
        )

      case _ =>
        Left("Missing nil return indicator")
    }
  }

  private def setOrError[A: Format](ua: UserAnswers, page: QuestionPage[A], value: A): Either[String, UserAnswers] =
    ua.set(page, value).toEither.left.map(_.getMessage)

  private def setIfPresent[A: Format](
    ua: UserAnswers,
    page: QuestionPage[A],
    value: Option[A]
  ): Either[String, UserAnswers] =
    value match {
      case Some(v) => setOrError(ua, page, v)
      case None    => Right(ua)
    }

  private def populateCommonReturnAnswers(
    ua: UserAnswers,
    instanceId: String,
    returnType: ReturnType,
    monthlyReturn: MonthlyReturn,
    resubmissionId: Option[Long],
    contractorName: Option[String]
  ): Either[String, UserAnswers] =
    for {
      ua1 <- setOrError(ua, CisIdPage, instanceId)
      ua2 <- setOrError(ua1, ReturnTypePage, returnType)
      ua3 <- setOrError(
               ua2,
               DateConfirmPaymentsPage,
               LocalDate.of(monthlyReturn.taxYear, monthlyReturn.taxMonth, 5)
             )
      ua4 <- setIfPresent(ua3, SubmitInactivityRequestPage, deriveSubmitInactivityRequest(monthlyReturn))
      ua5 <- setIfPresent(ua4, ResubmissionIdPage, resubmissionId)
      ua6 <- setIfPresent(ua5, ContractorNamePage, contractorName)
    } yield ua6

  private def populateCommonReturnAnswers(
    ua: UserAnswers,
    id: String,
    instanceId: String,
    returnType: ReturnType,
    monthlyReturn: MonthlyReturn,
    resubmissionId: Option[Long],
    contractorName: Option[String]
  ): Either[String, UserAnswers] =
    for {
      ua1 <- setOrError(ua, CisIdPage(id), instanceId)
      ua2 <- setOrError(ua1, ReturnTypePage(id), returnType)
      ua3 <- setOrError(
               ua2,
               DateConfirmPaymentsPage(id),
               LocalDate.of(monthlyReturn.taxYear, monthlyReturn.taxMonth, 5)
             )
      ua4 <- setIfPresent(ua3, SubmitInactivityRequestPage(id), deriveSubmitInactivityRequest(monthlyReturn))
      ua5 <- setIfPresent(ua4, ResubmissionIdPage(id), resubmissionId)
      ua6 <- setIfPresent(ua5, ContractorNamePage(id), contractorName)
    } yield ua6

  private def populateNilReturnAnswers(
    ua: UserAnswers,
    instanceId: String,
    monthlyReturn: MonthlyReturn,
    resubmissionId: Option[Long],
    contractorName: Option[String]
  ): Either[String, UserAnswers] = {
    val declarationSet =
      if (monthlyReturn.decInformationCorrect.contains("Y")) Set(Declaration.Confirmed) else Set.empty[Declaration]

    for {
      ua1 <- populateCommonReturnAnswers(
               ua = ua,
               instanceId = instanceId,
               returnType = MonthlyNilReturn,
               monthlyReturn = monthlyReturn,
               resubmissionId = resubmissionId,
               contractorName = contractorName
             )
      ua2 <- setOrError(ua1, DeclarationPage, declarationSet)
    } yield ua2
  }

  private def populateNilReturnAnswers(
    ua: UserAnswers,
    id: String,
    instanceId: String,
    monthlyReturn: MonthlyReturn,
    resubmissionId: Option[Long],
    contractorName: Option[String]
  ): Either[String, UserAnswers] = {
    val declarationSet =
      if (monthlyReturn.decInformationCorrect.contains("Y")) Set(Declaration.Confirmed) else Set.empty[Declaration]

    for {
      ua1 <- populateCommonReturnAnswers(
               ua = ua,
               id = id,
               instanceId = instanceId,
               returnType = MonthlyNilReturn,
               monthlyReturn = monthlyReturn,
               resubmissionId = resubmissionId,
               contractorName = contractorName
             )
      ua2 <- setOrError(ua1, DeclarationPage(id), declarationSet)
    } yield ua2
  }

  private def populateStandardReturnAnswers(
    ua: UserAnswers,
    instanceId: String,
    monthlyReturn: MonthlyReturn,
    monthlyReturnItems: Seq[MonthlyReturnItem],
    subcontractors: Seq[Subcontractor],
    resubmissionId: Option[Long],
    contractorName: Option[String]
  ): Either[String, UserAnswers] =
    for {
      ua1 <- populateCommonReturnAnswers(
               ua = ua,
               instanceId = instanceId,
               returnType = MonthlyStandardReturn,
               monthlyReturn = monthlyReturn,
               resubmissionId = resubmissionId,
               contractorName = contractorName
             )
      ua2 <- setIfPresent(
               ua1,
               EmploymentStatusDeclarationPage,
               deriveExplicitYesNo(monthlyReturn.decEmpStatusConsidered)
             )
      ua3 <- setIfPresent(
               ua2,
               VerifiedStatusDeclarationPage,
               deriveExplicitYesNo(monthlyReturn.decAllSubsVerified)
             )
      ua4 <- setOrError(
               ua3,
               PaymentDetailsConfirmationPage,
               true
             )
      ua5 <- setOrError(ua4, OriginalSubcontractorCountPage, subcontractors.size)
      ua6 <- populateStandardReturnItems(ua5, monthlyReturnItems, subcontractors)
    } yield ua6

  private def populateStandardReturnAnswers(
    ua: UserAnswers,
    id: String,
    instanceId: String,
    monthlyReturn: MonthlyReturn,
    monthlyReturnItems: Seq[MonthlyReturnItem],
    subcontractors: Seq[Subcontractor],
    resubmissionId: Option[Long],
    contractorName: Option[String]
  ): Either[String, UserAnswers] =
    for {
      ua1 <- populateCommonReturnAnswers(
               ua = ua,
               id = id,
               instanceId = instanceId,
               returnType = MonthlyStandardReturn,
               monthlyReturn = monthlyReturn,
               resubmissionId = resubmissionId,
               contractorName = contractorName
             )
      ua2 <- setIfPresent(
               ua1,
               EmploymentStatusDeclarationPage(id),
               deriveExplicitYesNo(monthlyReturn.decEmpStatusConsidered)
             )
      ua3 <- setIfPresent(
               ua2,
               VerifiedStatusDeclarationPage(id),
               deriveExplicitYesNo(monthlyReturn.decAllSubsVerified)
             )
      ua4 <- setOrError(ua3, PaymentDetailsConfirmationPage(id), true)
      ua5 <- setOrError(ua4, OriginalSubcontractorCountPage(id), subcontractors.size)
      ua6 <- populateStandardReturnItems(ua5, id, monthlyReturnItems, subcontractors)
    } yield ua6

  private def populateStandardReturnItems(
    ua: UserAnswers,
    items: Seq[MonthlyReturnItem],
    subcontractors: Seq[Subcontractor]
  ): Either[String, UserAnswers] =
    for {
      cleared <- ua.remove(SelectedSubcontractorPage.all).toEither.left.map(_.getMessage)
      updated <- items.zipWithIndex.foldLeft[Either[String, UserAnswers]](Right(cleared)) {
                   case (accEither, (item, index)) =>
                     val matchedSubcontractor =
                       item.subcontractorId.flatMap { id =>
                         subcontractors.find(_.subcontractorId == id)
                       }
                     val resolvedName         =
                       matchedSubcontractor
                         .flatMap(SubcontractorService.resolveDisplayName)
                         .getOrElse("No name provided")

                     for {
                       acc      <- accEither
                       pageIndex = index + 1
                       next     <- acc
                                     .set(
                                       SelectedSubcontractorPage(index + 1),
                                       SelectedSubcontractor(
                                         id = item.subcontractorId.getOrElse(0L),
                                         name = resolvedName,
                                         totalPaymentsMade = toBigDecimal(item.totalPayments),
                                         costOfMaterials = toBigDecimal(item.costOfMaterials),
                                         totalTaxDeducted = toBigDecimal(item.totalDeducted),
                                         verificationNumber = nonBlank(item.verificationNumber).orElse(
                                           matchedSubcontractor.flatMap(sub => nonBlank(sub.verificationNumber))
                                         )
                                       )
                                     )
                                     .toEither
                                     .left
                                     .map(_.getMessage)
                     } yield next
                 }
    } yield updated

  private def populateStandardReturnItems(
    ua: UserAnswers,
    id: String,
    items: Seq[MonthlyReturnItem],
    subcontractors: Seq[Subcontractor]
  ): Either[String, UserAnswers] =
    for {
      cleared <- ua.remove(SelectedSubcontractorPage.all(id)).toEither.left.map(_.getMessage)
      updated <- items.zipWithIndex.foldLeft[Either[String, UserAnswers]](Right(cleared)) {
                   case (accEither, (item, index)) =>
                     val matchedSubcontractor =
                       item.subcontractorId.flatMap { subId => // renamed from `id`: see below
                         subcontractors.find(_.subcontractorId == subId)
                       }
                     val resolvedName         =
                       matchedSubcontractor
                         .flatMap(_.displayName)
                         .getOrElse("No name provided")

                     for {
                       acc      <- accEither
                       pageIndex = index + 1
                       next     <- acc
                                     .set(
                                       SelectedSubcontractorForFlowPage(id, index + 1),
                                       SelectedSubcontractor(
                                         id = item.subcontractorId.getOrElse(0L),
                                         name = resolvedName,
                                         totalPaymentsMade = toBigDecimal(item.totalPayments),
                                         costOfMaterials = toBigDecimal(item.costOfMaterials),
                                         totalTaxDeducted = toBigDecimal(item.totalDeducted),
                                         verificationNumber = nonBlank(item.verificationNumber).orElse(
                                           matchedSubcontractor.flatMap(sub => nonBlank(sub.verificationNumber))
                                         )
                                       )
                                     )
                                     .toEither
                                     .left
                                     .map(_.getMessage)
                     } yield next
                 }
    } yield updated

  private def deriveExplicitYesNo(value: Option[String]): Option[Boolean] =
    value match {
      case Some("Y") => Some(true)
      case Some("N") => Some(false)
      case _         => None
    }

  private def deriveSubmitInactivityRequest(monthlyReturn: MonthlyReturn): Option[Boolean] =
    if (monthlyReturn.decNoMoreSubPayments.contains("Y")) {
      Some(true)
    } else {
      Some(false)
    }

  private def getCisId(ua: UserAnswers): Future[String] =
    ua.get(CisIdPage) match {
      case Some(id) => Future.successful(id)
      case None     => Future.failed(new RuntimeException("CIS ID not found in session data"))
    }

  private def getTaxYear(ua: UserAnswers): Future[Int] =
    ua.get(DateConfirmPaymentsPage) match {
      case Some(date) => Future.successful(date.getYear)
      case None       => Future.failed(new RuntimeException("Date confirm nil payments not found in session data"))
    }

  private def getTaxMonth(ua: UserAnswers): Future[Int] =
    ua.get(DateConfirmPaymentsPage) match {
      case Some(date) => Future.successful(date.getMonthValue)
      case None       => Future.failed(new RuntimeException("Date confirm nil payments not found in session data"))
    }

  private def getInfoCorrectOrDefault(ua: UserAnswers): Future[String] =
    ua.get(DeclarationPage) match {
      case Some(selections: Set[Declaration]) if selections.contains(Declaration.Confirmed) =>
        Future.successful("Y")
      case _                                                                                =>
        Future.successful("N")
    }

  private def getNilNoPaymentsOrDefault(ua: UserAnswers): Future[String] =
    ua.get(SubmitInactivityRequestPage) match {
      case Some(true) => Future.successful("Y")
      case _          => Future.successful("N")
    }

  private def callBackendToCreate(
    cisId: String,
    year: Int,
    month: Int,
    infoCorrect: String,
    nilNoPayments: String
  )(implicit hc: HeaderCarrier): Future[NilMonthlyReturnResponse] = {
    val payload = NilMonthlyReturnRequest(
      instanceId = cisId,
      taxYear = year,
      taxMonth = month,
      decInformationCorrect = infoCorrect,
      decNilReturnNoPayments = nilNoPayments
    )

    logger.info(s"[MonthlyReturnService] Calling BE  to create FormP monthly nil return for $cisId $year/$month")
    cisConnector.createNilMonthlyReturn(payload).andThen {
      case scala.util.Success(r) =>
        logger.info(s"[MonthlyReturnService] FormP monthly nil return creation completed successfully")
      case scala.util.Failure(e) => logger.error("[MonthlyReturnService] BE call failed", e)
    }
  }

  private def persistStatus(ua: UserAnswers, status: String): Future[UserAnswers] =
    ua.set(NilReturnStatusPage, status) match {
      case scala.util.Success(updated) => sessionRepository.set(updated).map(_ => updated)
      case scala.util.Failure(err)     => Future.failed(err)
    }

  // DTR-9431 overloaded method to support subjourney id for nil return creation
  private def persistStatus(ua: UserAnswers, status: String, id: String): Future[UserAnswers] =
    ua.set(NilReturnStatusPage(id), status) match {
      case scala.util.Success(updated) => sessionRepository.set(updated).map(_ => updated)
      case scala.util.Failure(err)     => Future.failed(err)
    }
}
