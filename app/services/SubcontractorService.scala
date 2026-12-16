/*
 * Copyright 2026 HM Revenue & Customs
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

import models.UserAnswers
import models.monthlyreturns.SelectSubcontractorsPageModel
import models.requests.GetMonthlyReturnForEditRequest
import models.amend.{Subcontractor as AmendSubcontractor, WhichSubcontractorsToAddPageModel}
import models.monthlyreturns.Subcontractor
import models.submission.SubcontractorType
import pages.monthlyreturns.{ReturnTypePage, SelectedSubcontractorPage}

import scala.util.Try
import services.SubcontractorService.{TAX_YEAR_START_DAY, TAX_YEAR_START_MONTH, resolveSubcontractorName}
import uk.gov.hmrc.http.HeaderCarrier
import utils.Normalise.nonBlank
import utils.Utils
import viewmodels.SelectSubcontractorsViewModel

import java.time.{LocalDate, LocalDateTime}
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class SubcontractorService @Inject() (monthlyReturnService: MonthlyReturnService)(using ExecutionContext) {

  def verificationPeriodStart(today: LocalDate): LocalDate = {
    val dateTwoYearsAgo       = today.minusYears(2)
    val taxYearCandidate      = dateTwoYearsAgo.getYear
    val taxYearStartCandidate = LocalDate.of(taxYearCandidate, TAX_YEAR_START_MONTH, TAX_YEAR_START_DAY)

    val taxYear =
      if (dateTwoYearsAgo.isBefore(taxYearStartCandidate)) {
        taxYearCandidate - 1
      } else {
        taxYearCandidate
      }

    LocalDate.of(taxYear, TAX_YEAR_START_MONTH, TAX_YEAR_START_DAY)
  }

  def verificationRequired(
    verified: Option[String],
    verificationDate: Option[LocalDateTime],
    lastMonthlyReturnDate: Option[LocalDateTime],
    verificationPeriodStart: LocalDate
  ): Boolean = {
    val isVerified = verified.contains("Y")

    if (!isVerified || verificationDate.isEmpty) {
      true
    } else {
      val verificationDateOk = verificationDate
        .map(_.toLocalDate)
        .exists(date => !date.isBefore(verificationPeriodStart))

      val lastMonthlyReturnOk = lastMonthlyReturnDate
        .map(_.toLocalDate)
        .exists(date => !date.isBefore(verificationPeriodStart))

      !(verificationDateOk || lastMonthlyReturnOk)
    }
  }

  // Build the page model for MR-03-02a

  def buildSelectSubcontractorPage(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    defaultSelection: Option[Boolean],
    userAnswers: Option[UserAnswers] = None,
    today: LocalDate = LocalDate.now()
  )(implicit hc: HeaderCarrier): Future[SelectSubcontractorsPageModel] =
    buildSelectSubcontractorPageInternal(
      cisId,
      taxMonth,
      taxYear,
      defaultSelection,
      userAnswers,
      None,
      today
    )

  // Multi-tab: Build the page model for an ID-scoped monthly return.
  def buildSelectSubcontractorPage(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    defaultSelection: Option[Boolean],
    userAnswers: Option[UserAnswers],
    id: String
  )(implicit hc: HeaderCarrier): Future[SelectSubcontractorsPageModel] =
    buildSelectSubcontractorPageInternal(
      cisId,
      taxMonth,
      taxYear,
      defaultSelection,
      userAnswers,
      Some(id),
      LocalDate.now()
    )

  // Multi-tab: Shared implementation for legacy and ID-scoped journeys.
  private def buildSelectSubcontractorPageInternal(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    defaultSelection: Option[Boolean],
    userAnswers: Option[UserAnswers],
    id: Option[String],
    today: LocalDate
  )(implicit hc: HeaderCarrier): Future[SelectSubcontractorsPageModel] =
    monthlyReturnService
      .retrieveMonthlyReturnForEditDetails(GetMonthlyReturnForEditRequest(cisId, taxMonth, taxYear, false))
      .map { data =>

        val previouslyIncludedResourceRefs: Set[Long] =
          data.monthlyReturnItems.flatMap(_.itemResourceReference).toSet

        val periodStart = verificationPeriodStart(today)

        val rows: Seq[(SelectSubcontractorsViewModel, Boolean)] =
          data.subcontractors.map { subcontractor =>
            val includedLastMonth = subcontractor.subbieResourceRef.exists(previouslyIncludedResourceRefs.contains)

            val required = verificationRequired(
              subcontractor.verified,
              subcontractor.verificationDate,
              subcontractor.lastMonthlyReturnDate,
              periodStart
            )

            val verificationNumber: Option[String] =
              if (!required) subcontractor.verificationNumber.map(_.trim).filter(_.nonEmpty) else None

            val taxTreatment: Option[String] =
              if (!required) {
                subcontractor.taxTreatment
                  .map(_.trim.toLowerCase)
                  .collect {
                    case "net"       => "monthlyreturns.selectSubcontractors.taxTreatment.standard"
                    case "unmatched" => "monthlyreturns.selectSubcontractors.taxTreatment.higher"
                    case "gross"     => "monthlyreturns.selectSubcontractors.taxTreatment.gross"
                  }
              } else None

            val viewModel = SelectSubcontractorsViewModel(
              id = subcontractor.subcontractorId.toInt,
              name = resolveSubcontractorName(subcontractor),
              verificationRequired = required,
              verificationNumber = verificationNumber,
              taxTreatment = taxTreatment
            )

            (viewModel, includedLastMonth)
          }

        val (subcontractorViewModels, includedLastMonthFlags) =
          Utils.sortByName(rows) { case (vm, _) => vm.name }.unzip

        val selectedSubcontractors         = id match {
          case Some(value) => userAnswers.flatMap(_.get(SelectedSubcontractorPage.all(value))).getOrElse(Map.empty)
          case None        => userAnswers.flatMap(_.get(SelectedSubcontractorPage.all)).getOrElse(Map.empty)
        }
        val initiallySelectedIds: Seq[Int] = defaultSelection match {
          case Some(true)                              => subcontractorViewModels.map(_.id)
          case Some(false)                             => Seq.empty
          case None if selectedSubcontractors.nonEmpty => selectedSubcontractors.values.map(_.id.toInt).toSeq
          case None                                    =>
            subcontractorViewModels
              .zip(includedLastMonthFlags)
              .collect { case (vm, true) => vm.id }
        }

        SelectSubcontractorsPageModel(
          subcontractors = subcontractorViewModels,
          initiallySelectedIds = initiallySelectedIds,
          fullSubcontractors = data.subcontractors
        )
      }

  def buildAmendWhichSubcontractorsPage(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    userAnswers: Option[UserAnswers] = None,
    isAmendment: Boolean = true
  )(implicit hc: HeaderCarrier): Future[WhichSubcontractorsToAddPageModel] =
    buildAmendWhichSubcontractorsPageInternal(
      cisId,
      taxMonth,
      taxYear,
      userAnswers,
      isAmendment,
      None
    )

  // Multi-tab: Build the amendment subcontractor page model for an ID-scoped journey.
  def buildAmendWhichSubcontractorsPage(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    userAnswers: Option[UserAnswers],
    isAmendment: Boolean,
    id: String
  )(implicit hc: HeaderCarrier): Future[WhichSubcontractorsToAddPageModel] =
    buildAmendWhichSubcontractorsPageInternal(
      cisId,
      taxMonth,
      taxYear,
      userAnswers,
      isAmendment,
      Some(id)
    )

  // Multi-tab: Shared implementation for legacy and ID-scoped amendment journeys.
  private def buildAmendWhichSubcontractorsPageInternal(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    userAnswers: Option[UserAnswers],
    isAmendment: Boolean,
    id: Option[String]
  )(implicit hc: HeaderCarrier): Future[WhichSubcontractorsToAddPageModel] =
    monthlyReturnService
      .retrieveMonthlyReturnForEditDetails(GetMonthlyReturnForEditRequest(cisId, taxMonth, taxYear, isAmendment))
      .map { data =>

        val previouslyIncludedResourceRefs: Set[Long] =
          data.monthlyReturnItems.flatMap(_.itemResourceReference).toSet

        val subcontractors: Seq[AmendSubcontractor] =
          data.subcontractors.map { sub =>
            AmendSubcontractor(
              id = sub.subcontractorId.toString,
              name = SubcontractorService.resolveIndividualName(sub).getOrElse(resolveSubcontractorName(sub))
            )
          }

        val selectedIds = id match {
          case Some(value) =>
            userAnswers.flatMap(_.get(pages.amend.WhichSubcontractorsToAddPage(value)))
          case None        =>
            userAnswers.flatMap(_.get(pages.amend.WhichSubcontractorsToAddPage))
        }

        val preSelectedIds: Set[String] =
          selectedIds match {
            case Some(ids) => ids
            case None      =>
              val knownIds     = data.subcontractors.map(_.subcontractorId).toSet
              val idsFromRefs  = data.subcontractors
                .filter(sub => sub.subbieResourceRef.exists(previouslyIncludedResourceRefs.contains))
                .map(_.subcontractorId)
              val idsFromItems = data.monthlyReturnItems.flatMap(_.subcontractorId).filter(knownIds.contains)
              (idsFromRefs ++ idsFromItems).map(_.toString).toSet
          }

        val submissionStatus = data.monthlyReturn.headOption.flatMap(_.status)

        WhichSubcontractorsToAddPageModel(
          subcontractors = subcontractors,
          preSelectedIds = preSelectedIds,
          status = submissionStatus,
          fullSubcontractors = data.subcontractors
        )
      }

  // Multi-tab
  def buildAmendWhichSubcontractorsPageWithId(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    id: String,
    userAnswers: Option[UserAnswers] = None,
    isAmendment: Boolean = true
  )(implicit hc: HeaderCarrier): Future[WhichSubcontractorsToAddPageModel] =
    monthlyReturnService
      .retrieveMonthlyReturnForEditDetails(GetMonthlyReturnForEditRequest(cisId, taxMonth, taxYear, isAmendment))
      .map { data =>

        val previouslyIncludedResourceRefs: Set[Long] =
          data.monthlyReturnItems.flatMap(_.itemResourceReference).toSet

        val subcontractors: Seq[AmendSubcontractor] =
          Utils.sortByName(
            data.subcontractors.map { sub =>
              AmendSubcontractor(
                id = sub.subcontractorId.toString,
                name = resolveSubcontractorName(sub)
              )
            }
          )(_.name)

        val preSelectedIds: Set[String] =
          userAnswers.flatMap(_.get(pages.amend.WhichSubcontractorsToAddPage(id))) match {
            case Some(ids) => ids
            case None      =>
              val knownIds     = data.subcontractors.map(_.subcontractorId).toSet
              val idsFromRefs  = data.subcontractors
                .filter(sub => sub.subbieResourceRef.exists(previouslyIncludedResourceRefs.contains))
                .map(_.subcontractorId)
              val idsFromItems = data.monthlyReturnItems.flatMap(_.subcontractorId).filter(knownIds.contains)
              (idsFromRefs ++ idsFromItems).map(_.toString).toSet
          }

        val submissionStatus = data.monthlyReturn.headOption.flatMap(_.status)

        WhichSubcontractorsToAddPageModel(
          subcontractors = subcontractors,
          preSelectedIds = preSelectedIds,
          status = submissionStatus,
          fullSubcontractors = data.subcontractors
        )
      }

  def getSelectedSubcontractorsForFinalValidation(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    ua: UserAnswers
  )(using hc: HeaderCarrier): Future[Seq[Subcontractor]] =
    ua.get(SelectedSubcontractorPage.all) match {

      case None =>
        Future.failed(new IllegalStateException("SelectedSubcontractorPage is missing from user answers"))

      case Some(selectedSubcontractors) =>
        val selectedIds: Set[Long] =
          selectedSubcontractors.values.map(_.id).toSet

        val fullSubcontractorsFuture: Future[Seq[Subcontractor]] =
          ua.get(ReturnTypePage) match {

            case Some(returnType) if returnType.amendmentFlag == "Y" =>
              buildAmendWhichSubcontractorsPage(
                cisId,
                taxMonth,
                taxYear,
                Some(ua)
              ).map(_.fullSubcontractors)

            case Some(_) =>
              buildSelectSubcontractorPage(
                cisId,
                taxMonth,
                taxYear,
                None,
                Some(ua)
              ).map(_.fullSubcontractors)

            case None =>
              Future.failed(
                new IllegalStateException("ReturnTypePage is missing when loading subcontractors for Final Validation")
              )
          }

        fullSubcontractorsFuture.flatMap { fullSubcontractors =>

          val loadedIds  = fullSubcontractors.map(_.subcontractorId).toSet
          val missingIds = selectedIds -- loadedIds

          if (missingIds.nonEmpty) {
            Future.failed(
              new IllegalStateException(
                s"Unable to load selected subcontractors for Final Validation: " +
                  missingIds.toSeq.sorted.mkString(",")
              )
            )
          } else {
            Future.successful(
              fullSubcontractors.filter { subcontractor =>
                selectedIds.contains(subcontractor.subcontractorId)
              }
            )
          }
        }
    }

  // Multi-tab
  def getSelectedSubcontractorsForFinalValidation(
    cisId: String,
    taxMonth: Int,
    taxYear: Int,
    ua: UserAnswers,
    id: String
  )(using hc: HeaderCarrier): Future[Seq[Subcontractor]] =
    ua.get(SelectedSubcontractorPage.all(id)) match {

      case None =>
        Future.failed(new IllegalStateException("SelectedSubcontractorPage is missing from user answers"))

      case Some(selectedSubcontractors) =>
        val selectedIds: Set[Long] =
          selectedSubcontractors.values.map(_.id).toSet

        val fullSubcontractorsFuture: Future[Seq[Subcontractor]] =
          ua.get(ReturnTypePage(id)) match {

            case Some(returnType) if returnType.amendmentFlag == "Y" =>
              buildAmendWhichSubcontractorsPageWithId(
                cisId,
                taxMonth,
                taxYear,
                id,
                Some(ua)
              ).map(_.fullSubcontractors)

            case Some(_) =>
              buildSelectSubcontractorPage(
                cisId,
                taxMonth,
                taxYear,
                None,
                Some(ua),
                id
              ).map(_.fullSubcontractors)

            case None =>
              Future.failed(
                new IllegalStateException("ReturnTypePage is missing when loading subcontractors for Final Validation")
              )
          }

        fullSubcontractorsFuture.flatMap { fullSubcontractors =>

          val loadedIds  = fullSubcontractors.map(_.subcontractorId).toSet
          val missingIds = selectedIds -- loadedIds

          if (missingIds.nonEmpty) {
            Future.failed(
              new IllegalStateException(
                s"Unable to load selected subcontractors for Final Validation: " +
                  missingIds.toSeq.sorted.mkString(",")
              )
            )
          } else {
            Future.successful(
              fullSubcontractors.filter { subcontractor =>
                selectedIds.contains(subcontractor.subcontractorId)
              }
            )
          }
        }
    }

}

object SubcontractorService {
  private val TAX_YEAR_START_MONTH = 4
  private val TAX_YEAR_START_DAY   = 6

  private val NoNameProvided = "No name provided"

  def resolveSubcontractorName(sub: Subcontractor): String =
    sub.subcontractorType.flatMap(t => Try(SubcontractorType.fromString(t)).toOption) match {
      case Some(SubcontractorType.SoleTrader)  =>
        (nonBlank(sub.firstName), nonBlank(sub.surname)) match {
          case (Some(first), Some(last)) => s"$last, $first"
          case (_, Some(last))           => last
          case _                         => nonBlank(sub.tradingName).getOrElse(NoNameProvided)
        }
      case Some(SubcontractorType.Company)     =>
        nonBlank(sub.tradingName).getOrElse(NoNameProvided)
      case Some(SubcontractorType.Trust)       =>
        nonBlank(sub.tradingName).getOrElse(NoNameProvided)
      case Some(SubcontractorType.Partnership) =>
        nonBlank(sub.partnershipTradingName)
          .orElse(nonBlank(sub.tradingName))
          .getOrElse(NoNameProvided)
      case _                                   =>
        NoNameProvided
    }

  def resolveIndividualName(sub: Subcontractor): Option[String] = {
    val isIndividual: Boolean = sub.subcontractorType
      .flatMap(t => Try(SubcontractorType.fromString(t)).toOption)
      .contains(SubcontractorType.SoleTrader)

    val surname: Option[String]  = if (isIndividual) nonBlank(sub.surname) else None
    val forename: Option[String] = nonBlank(sub.firstName).orElse(nonBlank(sub.secondName))

    surname.map(s => forename.fold(s)(f => s"$s, $f"))
  }

  def resolveDisplayName(sub: Subcontractor): Option[String] =
    resolveIndividualName(sub).orElse(nonBlank(sub.displayName))

}
