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

package controllers.monthlyreturns

import base.SpecBase
import controllers.monthlyreturns
import models.agent.AgentClientData
import models.monthlyreturns.{ContractorScheme, GetAllMonthlyReturnDetailsResponse, SubmissionConfirmationCache}
import models.requests.GetMonthlyReturnForEditRequest
import models.{ReturnType, UserAnswers}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, verifyNoInteractions, when}
import org.scalatestplus.mockito.MockitoSugar.mock
import pages.agent.AgentClientDataPage
import pages.monthlyreturns.{CisIdPage, ConfirmationByEmailPage, ContractorNamePage, DateConfirmPaymentsPage, EnterYourEmailAddressPage, ReturnTypePage, SubmissionConfirmationCachePage}
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.MonthlyReturnService
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import viewmodels.checkAnswers.monthlyreturns.SubmittedNoReceiptViewModel
import views.html.monthlyreturns.SubmittedNoReceiptView

import java.time.format.DateTimeFormatter
import java.time.*
import java.util.{Locale, UUID}
import scala.concurrent.Future

class SubmittedNoReceiptControllerSpec extends SpecBase {

  val email: String              = "test@test.com"
  val periodEnd: LocalDate       = LocalDate.of(2018, 3, 5)
  val fixedInstant: Instant      = Instant.parse("2017-01-06T08:46:00Z")
  val contractorName: String     = "PAL 355 Scheme"
  val employerRef: String        = "taxOfficeNumber/taxOfficeReference"
  val submissionType: ReturnType = ReturnType.MonthlyNilReturn
  val cisId                      = "1"

  private val dmyFmt  = DateTimeFormatter.ofPattern("MMMM uuuu").withLocale(Locale.UK)
  private val timeFmt = DateTimeFormatter.ofPattern("h:mma").withLocale(Locale.UK)
  private val london  = ZoneId.of("Europe/London")

  protected lazy val ukNow: ZonedDateTime =
    ZonedDateTime.ofInstant(fixedInstant, london)

  protected lazy val submittedTime: String =
    ukNow.format(timeFmt).toLowerCase

  protected lazy val submittedDate: String =
    ukNow.format(DateTimeFormatter.ofPattern("d MMMM uuuu"))

  val baseUa: UserAnswers =
    userAnswersWithCisId
      .set(ContractorNamePage, contractorName)
      .success
      .value
      .set(EnterYourEmailAddressPage, email)
      .success
      .value
      .set(DateConfirmPaymentsPage, periodEnd)
      .success
      .value
      .set(ReturnTypePage, submissionType)
      .success
      .value

  lazy val request =
    FakeRequest(GET, routes.SubmittedNoReceiptController.onPageLoad.url)

  val monthlyReturnResponse = GetAllMonthlyReturnDetailsResponse(
    scheme = Seq(
      ContractorScheme(
        schemeId = 1,
        instanceId = "CIS-123",
        accountsOfficeReference = "123PA12345678",
        taxOfficeNumber = "123",
        taxOfficeReference = "AB456",
        name = Some(contractorName)
      )
    ),
    monthlyReturn = Seq.empty,
    subcontractors = Seq.empty,
    monthlyReturnItems = Seq.empty,
    submission = Seq.empty
  )

  val monthlyReturnResponseWithoutContractorName = GetAllMonthlyReturnDetailsResponse(
    scheme = Seq(
      ContractorScheme(
        schemeId = 1,
        instanceId = "CIS-123",
        accountsOfficeReference = "123PA12345678",
        taxOfficeNumber = "123",
        taxOfficeReference = "AB456",
        name = None
      )
    ),
    monthlyReturn = Seq.empty,
    subcontractors = Seq.empty,
    monthlyReturnItems = Seq.empty,
    submission = Seq.empty
  )

  "SubmittedNoReceiptController" - {

    "contractor" - {

      "onPageLoad" - {

        "must return OK and render the expected view" in {

          val mockService = mock[MonthlyReturnService]
          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          )
            .thenReturn(Future.successful(monthlyReturnResponse))
          when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
            .thenReturn(Future.unit)

          val app =
            applicationBuilder(userAnswers = Some(baseUa))
              .overrides(
                bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                bind[MonthlyReturnService].toInstance(mockService)
              )
              .build()

          val view = app.injector.instanceOf[SubmittedNoReceiptView]

          val expectedHtml =
            view(
              SubmittedNoReceiptViewModel(
                periodEnd = periodEnd.format(dmyFmt),
                submittedTime = submittedTime,
                submittedDate = submittedDate,
                contractorName = Some(contractorName),
                empRef = employerRef,
                email = email,
                submissionType = submissionType,
                cisId = cisId
              )
            )(request, applicationConfig, messages(app)).toString

          running(app) {
            val result = route(app, request).value
            status(result) mustBe OK
            contentAsString(result) mustBe expectedHtml
          }
        }

        "must redirect to Unauthorised Organisation Affinity if cisId is missing from UserAnswers" in {

          val app = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

          running(app) {
            val result = route(app, request).value
            status(result) mustBe SEE_OTHER
            redirectLocation(result).value mustBe
              controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad().url
          }
        }

        "must render without the contractor name row if contractorName missing" in {
          val mockService = mock[MonthlyReturnService]
          when(mockService.getSchemeEmail(any[String])(any[HeaderCarrier])).thenReturn(Future.successful(None))
          when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])).thenReturn(Future.unit)
          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          )
            .thenReturn(Future.successful(monthlyReturnResponseWithoutContractorName))

          val incompleteUa =
            userAnswersWithCisId
              .set(DateConfirmPaymentsPage, periodEnd)
              .success
              .value
              .set(ReturnTypePage, submissionType)
              .success
              .value

          val app = applicationBuilder(userAnswers = Some(incompleteUa))
            .overrides(
              bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
              bind[MonthlyReturnService].toInstance(mockService)
            )
            .build()

          running(app) {
            val result = route(app, request).value
            status(result) mustEqual OK
            contentAsString(result) must not include "Contractor name"
          }
        }

        "must throw if taxPeriodEnd is missing" in {

          val mockService = mock[MonthlyReturnService]
          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          )
            .thenReturn(Future.successful(monthlyReturnResponseWithoutContractorName))

          val incompleteUa =
            userAnswersWithCisId
              .set(ContractorNamePage, contractorName)
              .success
              .value
              .set(EnterYourEmailAddressPage, email)
              .success
              .value
              .set(ReturnTypePage, submissionType)
              .success
              .value

          val app = applicationBuilder(userAnswers = Some(incompleteUa))
            .overrides(
              bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
              bind[MonthlyReturnService].toInstance(mockService)
            )
            .build()

          running(app) {
            val result = route(app, request).value
            status(result) mustBe SEE_OTHER
            redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
          }
        }

        "must throw if employerReference is missing" in {

          val mockService = mock[MonthlyReturnService]
          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          )
            .thenReturn(Future.successful(monthlyReturnResponse))

          val app = applicationBuilder(userAnswers = Some(baseUa), hasEmployeeRef = false)
            .overrides(
              bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
              bind[MonthlyReturnService].toInstance(mockService)
            )
            .build()

          running(app) {
            val thrown = intercept[IllegalStateException] {
              await(route(app, request).get)
            }
            thrown.getMessage must include("employerReference missing for userId=")
          }

        }

        "must call monthlyReturnService and use returned email when EnterYourEmailAddressPage is missing" in {

          val fallbackEmail = "fallback@test.com"

          val uaWithoutEmail =
            userAnswersWithCisId
              .set(ContractorNamePage, contractorName)
              .success
              .value
              .set(DateConfirmPaymentsPage, periodEnd)
              .success
              .value
              .set(ReturnTypePage, submissionType)
              .success
              .value

          val mockService = mock[MonthlyReturnService]

          when(mockService.getSchemeEmail(any())(any()))
            .thenReturn(Future.successful(Some(fallbackEmail)))

          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          )
            .thenReturn(Future.successful(monthlyReturnResponse))
          when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
            .thenReturn(Future.unit)

          val app =
            applicationBuilder(userAnswers = Some(uaWithoutEmail))
              .overrides(
                bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                bind[MonthlyReturnService].toInstance(mockService)
              )
              .build()

          val view = app.injector.instanceOf[SubmittedNoReceiptView]

          val expectedHtml =
            view(
              SubmittedNoReceiptViewModel(
                periodEnd = periodEnd.format(dmyFmt),
                submittedTime = submittedTime,
                submittedDate = submittedDate,
                contractorName = Some(contractorName),
                empRef = employerRef,
                email = fallbackEmail,
                submissionType = submissionType,
                cisId = cisId
              )
            )(request, applicationConfig, messages(app)).toString

          running(app) {
            val result = route(app, request).value

            status(result) mustBe OK
            contentAsString(result) mustBe expectedHtml
          }

          verify(mockService).getSchemeEmail(any())(any())
          verify(mockService).completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])
          verify(mockService).retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
            any[HeaderCarrier]
          )
        }

        "must not display email or call getSchemeEmail when ConfirmationByEmailPage is false" in {

          val uaNoEmail =
            baseUa
              .set(ConfirmationByEmailPage, false)
              .success
              .value
              .remove(EnterYourEmailAddressPage)
              .success
              .value

          val mockService = mock[MonthlyReturnService]

          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          ).thenReturn(Future.successful(monthlyReturnResponse))

          when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
            .thenReturn(Future.unit)

          val app =
            applicationBuilder(userAnswers = Some(uaNoEmail))
              .overrides(
                bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                bind[MonthlyReturnService].toInstance(mockService)
              )
              .build()

          val view = app.injector.instanceOf[SubmittedNoReceiptView]

          val expectedHtml =
            view(
              SubmittedNoReceiptViewModel(
                periodEnd = periodEnd.format(dmyFmt),
                submittedTime = submittedTime,
                submittedDate = submittedDate,
                contractorName = Some(contractorName),
                empRef = employerRef,
                email = "",
                submissionType = submissionType,
                cisId = cisId
              )
            )(request, applicationConfig, messages(app)).toString

          running(app) {
            val result = route(app, request).value

            status(result) mustBe OK
            contentAsString(result) mustBe expectedHtml
          }

          verify(mockService, never()).getSchemeEmail(any())(any())
          verify(mockService).retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
            any[HeaderCarrier]
          )
          verify(mockService).completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])
        }

        "must throw if returnTypePage is missing" in {

          val mockService = mock[MonthlyReturnService]
          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          )
            .thenReturn(Future.successful(monthlyReturnResponse))

          val incompleteUa =
            userAnswersWithCisId
              .set(ContractorNamePage, contractorName)
              .success
              .value
              .set(DateConfirmPaymentsPage, periodEnd)
              .success
              .value
              .set(EnterYourEmailAddressPage, email)
              .success
              .value

          val app = applicationBuilder(userAnswers = Some(incompleteUa))
            .overrides(
              bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
              bind[MonthlyReturnService].toInstance(mockService)
            )
            .build()

          running(app) {
            val thrown = intercept[IllegalStateException] {
              await(route(app, request).get)
            }
            thrown.getMessage must include("ReturnTypePage missing from userAnswers")
          }
        }

        "when SubmissionConfirmationCachePage is present" - {

          val cache = SubmissionConfirmationCache(
            periodEnd = "March 2018",
            contractorName = Some(contractorName),
            email = email,
            submittedTime = "8:46am",
            submittedDate = "6 January 2017"
          )

          "must use cached values and not call the monthly return service" in {
            val uaWithCache = baseUa
              .set(SubmissionConfirmationCachePage, cache)
              .success
              .value

            val mockService = mock[MonthlyReturnService]

            val app = applicationBuilder(userAnswers = Some(uaWithCache))
              .overrides(bind[MonthlyReturnService].toInstance(mockService))
              .build()

            running(app) {
              val result = route(app, request).value
              status(result) mustBe OK
              val body   = contentAsString(result)
              body must include(cache.periodEnd)
              body must include(cache.contractorName.get)
              body must include(cache.email)
              verify(mockService, never()).retrieveMonthlyReturnForEditDetails(any())(any())
              verify(mockService, never()).completeSubmissionJourney(any())(any())
            }
          }

          "must throw if ReturnTypePage is missing when using cache" in {
            val uaWithCache = userAnswersWithCisId
              .set(SubmissionConfirmationCachePage, cache)
              .success
              .value

            val mockService = mock[MonthlyReturnService]

            val app = applicationBuilder(userAnswers = Some(uaWithCache))
              .overrides(bind[MonthlyReturnService].toInstance(mockService))
              .build()

            running(app) {
              val thrown = intercept[IllegalStateException] {
                await(route(app, request).get)
              }
              thrown.getMessage must include("[SubmittedNoReceipt] ReturnTypePage missing from userAnswers")
            }
          }
        }

        "must redirect to Journey Recovery when monthly return service returns an UpstreamErrorResponse" in {
          val mockService = mock[MonthlyReturnService]

          val upstreamError = UpstreamErrorResponse(
            message = "Service unavailable",
            statusCode = INTERNAL_SERVER_ERROR
          )

          when(
            mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          ).thenReturn(Future.failed(upstreamError))

          val app =
            applicationBuilder(userAnswers = Some(baseUa))
              .overrides(
                bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                bind[MonthlyReturnService].toInstance(mockService)
              )
              .build()

          running(app) {
            val result = route(app, request).value

            status(result) mustBe SEE_OTHER
            redirectLocation(result).value mustBe
              controllers.routes.JourneyRecoveryController.onPageLoad().url
          }
        }

      }

      "agent" - {

        "onPageLoad" - {

          "must return OK and render the expected view" in {

            val mockService = mock[MonthlyReturnService]
            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponse))
            when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
              .thenReturn(Future.unit)

            val app =
              applicationBuilder(userAnswers = Some(baseUa))
                .overrides(
                  bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                  bind[MonthlyReturnService].toInstance(mockService)
                )
                .build()

            val view = app.injector.instanceOf[SubmittedNoReceiptView]

            val expectedHtml =
              view(
                SubmittedNoReceiptViewModel(
                  periodEnd = periodEnd.format(dmyFmt),
                  submittedTime = submittedTime,
                  submittedDate = submittedDate,
                  contractorName = Some(contractorName),
                  empRef = employerRef,
                  email = email,
                  submissionType = submissionType,
                  cisId = cisId
                )
              )(request, applicationConfig, messages(app)).toString

            running(app) {
              val result = route(app, request).value
              status(result) mustBe OK
              contentAsString(result) mustBe expectedHtml
            }
          }

          "must redirect to Unauthorised Agent Affinity if cisId is missing from UserAnswers" in {

            val app = applicationBuilder(userAnswers = Some(emptyUserAnswers), isAgent = true).build()

            running(app) {
              val result = route(app, request).value
              status(result) mustBe SEE_OTHER
              redirectLocation(result).value mustBe
                controllers.routes.UnauthorisedAgentAffinityController.onPageLoad().url
            }
          }

          "must render without the contractor name row if contractorName missing" in {

            val mockService = mock[MonthlyReturnService]
            when(mockService.getSchemeEmail(any[String])(any[HeaderCarrier])).thenReturn(Future.successful(None))
            when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])).thenReturn(Future.unit)
            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponseWithoutContractorName))

            val incompleteUa =
              userAnswersWithCisId
                .set(DateConfirmPaymentsPage, periodEnd)
                .success
                .value
                .set(ReturnTypePage, submissionType)
                .success
                .value

            val app = applicationBuilder(userAnswers = Some(incompleteUa))
              .overrides(
                bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                bind[MonthlyReturnService].toInstance(mockService)
              )
              .build()

            running(app) {
              val result = route(app, request).value
              status(result) mustEqual OK
              contentAsString(result) must not include "Contractor name"
            }
          }

          "must throw if employerReference is missing" in {

            val mockService = mock[MonthlyReturnService]
            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponse))

            lazy val agentDateWithoutTaxRefTaxNumber: AgentClientData =
              AgentClientData("CLIENT-123", "", "taxOfficeReference", Some("PAL 355 Scheme"))

            val incompleteUa = userAnswersWithCisId
              .set(AgentClientDataPage, agentDateWithoutTaxRefTaxNumber)
              .success
              .value
              .set(DateConfirmPaymentsPage, periodEnd)
              .success
              .value

            val app =
              applicationBuilder(userAnswers = Some(incompleteUa), hasEmployeeRef = false, isAgent = true)
                .overrides(
                  bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                  bind[MonthlyReturnService].toInstance(mockService)
                )
                .build()

            running(app) {
              val thrown = intercept[IllegalStateException] {
                await(route(app, request).get)
              }
              thrown.getMessage must include("employerReference missing for userId=")
            }

          }

          "must call monthlyReturnService and use returned email when EnterYourEmailAddressPage is missing" in {

            val fallbackEmail = "fallback@test.com"

            lazy val agentDateWithoutTaxRefTaxNumber: AgentClientData =
              AgentClientData("CLIENT-123", "taxOfficeNumber", "taxOfficeReference", Some("PAL 355 Scheme"))

            val uaWithoutEmail =
              userAnswersWithCisId
                .set(AgentClientDataPage, agentDateWithoutTaxRefTaxNumber)
                .success
                .value
                .set(ContractorNamePage, contractorName)
                .success
                .value
                .set(DateConfirmPaymentsPage, periodEnd)
                .success
                .value
                .set(ReturnTypePage, submissionType)
                .success
                .value

            val mockService = mock[MonthlyReturnService]

            when(mockService.getSchemeEmail(any())(any()))
              .thenReturn(Future.successful(Some(fallbackEmail)))
            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponse))
            when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
              .thenReturn(Future.unit)

            val app =
              applicationBuilder(userAnswers = Some(uaWithoutEmail), isAgent = true)
                .overrides(
                  bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                  bind[MonthlyReturnService].toInstance(mockService)
                )
                .build()

            val view = app.injector.instanceOf[SubmittedNoReceiptView]

            val expectedHtml =
              view(
                SubmittedNoReceiptViewModel(
                  periodEnd = periodEnd.format(dmyFmt),
                  submittedTime = submittedTime,
                  submittedDate = submittedDate,
                  contractorName = agentDateWithoutTaxRefTaxNumber.schemeName,
                  empRef = employerRef,
                  email = fallbackEmail,
                  submissionType = submissionType,
                  cisId = cisId
                )
              )(viewRequest(request, isAgent = true, Some(cisId)), applicationConfig, messages(app)).toString

            running(app) {
              val result = route(app, request).value

              status(result) mustBe OK
              contentAsString(result) mustBe expectedHtml
            }

            verify(mockService).getSchemeEmail(any())(any())
            verify(mockService).completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])
            verify(mockService).retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          }

          "must not display email or call getSchemeEmail when ConfirmationByEmailPage is false" in {

            lazy val agentData: AgentClientData =
              AgentClientData("CLIENT-123", "taxOfficeNumber", "taxOfficeReference", Some("PAL 355 Scheme"))

            val uaNoEmail =
              userAnswersWithCisId
                .set(AgentClientDataPage, agentData)
                .success
                .value
                .set(DateConfirmPaymentsPage, periodEnd)
                .success
                .value
                .set(ReturnTypePage, submissionType)
                .success
                .value
                .set(ConfirmationByEmailPage, false)
                .success
                .value

            val mockService = mock[MonthlyReturnService]

            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponse))
            when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
              .thenReturn(Future.unit)

            val app =
              applicationBuilder(userAnswers = Some(uaNoEmail), isAgent = true)
                .overrides(
                  bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                  bind[MonthlyReturnService].toInstance(mockService)
                )
                .build()

            val view = app.injector.instanceOf[SubmittedNoReceiptView]

            val expectedHtml =
              view(
                SubmittedNoReceiptViewModel(
                  periodEnd = periodEnd.format(dmyFmt),
                  submittedTime = submittedTime,
                  submittedDate = submittedDate,
                  contractorName = agentData.schemeName,
                  empRef = employerRef,
                  email = "",
                  submissionType = submissionType,
                  cisId = cisId
                )
              )(viewRequest(request, isAgent = true, Some(cisId)), applicationConfig, messages(app)).toString

            running(app) {
              val result = route(app, request).value

              status(result) mustBe OK
              contentAsString(result) mustBe expectedHtml
            }

            verify(mockService, never()).getSchemeEmail(any())(any())
            verify(mockService).completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])
            verify(mockService).retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          }

          "must throw if returnTypePage is missing" in {

            val mockService = mock[MonthlyReturnService]
            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponse))

            lazy val agentDateWithoutTaxRefTaxNumber: AgentClientData =
              AgentClientData("CLIENT-123", "taxOfficeNumber", "taxOfficeReference", Some("PAL 355 Scheme"))

            val incompleteUa =
              userAnswersWithCisId
                .set(AgentClientDataPage, agentDateWithoutTaxRefTaxNumber)
                .success
                .value
                .set(DateConfirmPaymentsPage, periodEnd)
                .success
                .value
                .set(EnterYourEmailAddressPage, email)
                .success
                .value

            val app = applicationBuilder(userAnswers = Some(incompleteUa), isAgent = true)
              .overrides(
                bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                bind[MonthlyReturnService].toInstance(mockService)
              )
              .build()

            running(app) {
              val thrown = intercept[IllegalStateException] {
                await(route(app, request).get)
              }
              thrown.getMessage must include("ReturnTypePage missing from userAnswers")
            }
          }

          "must default email to empty string when getSchemeEmail fails" in {

            val uaWithoutEmail =
              userAnswersWithCisId
                .set(ContractorNamePage, contractorName)
                .success
                .value
                .set(DateConfirmPaymentsPage, periodEnd)
                .success
                .value
                .set(ReturnTypePage, submissionType)
                .success
                .value

            val mockService = mock[MonthlyReturnService]

            when(mockService.getSchemeEmail(any())(any()))
              .thenReturn(Future.failed(new RuntimeException("scheme email failed")))
            when(
              mockService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
                any[HeaderCarrier]
              )
            )
              .thenReturn(Future.successful(monthlyReturnResponse))
            when(mockService.completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier]))
              .thenReturn(Future.unit)

            val app =
              applicationBuilder(userAnswers = Some(uaWithoutEmail))
                .overrides(
                  bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
                  bind[MonthlyReturnService].toInstance(mockService)
                )
                .build()

            val view = app.injector.instanceOf[SubmittedNoReceiptView]

            val expectedHtml =
              view(
                SubmittedNoReceiptViewModel(
                  periodEnd = periodEnd.format(dmyFmt),
                  submittedTime = submittedTime,
                  submittedDate = submittedDate,
                  contractorName = Some(contractorName),
                  empRef = employerRef,
                  email = "",
                  submissionType = submissionType,
                  cisId = cisId
                )
              )(request, applicationConfig, messages(app)).toString

            running(app) {
              val result = route(app, request).value

              status(result) mustBe OK
              contentAsString(result) mustBe expectedHtml
            }

            verify(mockService).getSchemeEmail(any())(any())
            verify(mockService).completeSubmissionJourney(any[UserAnswers])(any[HeaderCarrier])
            verify(mockService).retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
              any[HeaderCarrier]
            )
          }

        }

      }
    }

    "UUID-scoped journey" - {

      val flowId = UUID.randomUUID()
      val id     = flowId.toString

      val scopedAnswers = baseUa
        .setOrException(CisIdPage(id), "2")
        .setOrException(ReturnTypePage(id), ReturnType.MonthlyNilReturn)
        .setOrException(DateConfirmPaymentsPage(id), LocalDate.of(2024, 3, 5))
        .setOrException(ContractorNamePage(id), "Scoped Contractor")
        .setOrException(ConfirmationByEmailPage(id), true)
        .setOrException(EnterYourEmailAddressPage(id), "scoped@example.com")

      "must return OK using ID-scoped answers and complete the submission journey" in {

        val mockService = mock[MonthlyReturnService]

        when(
          mockService.retrieveMonthlyReturnForEditDetails(
            any[GetMonthlyReturnForEditRequest]
          )(
            any[HeaderCarrier]
          )
        ).thenReturn(Future.successful(monthlyReturnResponseWithoutContractorName))

        when(
          mockService.completeSubmissionJourney(
            any[UserAnswers],
            any[String]
          )(
            any[HeaderCarrier]
          )
        ).thenReturn(Future.unit)

        val app = applicationBuilder(userAnswers = Some(scopedAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[Clock].toInstance(Clock.fixed(fixedInstant, ZoneOffset.UTC)),
            bind[MonthlyReturnService].toInstance(mockService)
          )
          .build()

        running(app) {
          val request = FakeRequest(
            GET,
            routes.SubmittedNoReceiptController.onPageLoadWithId(flowId).url
          )

          val result = route(app, request).value

          status(result) mustBe OK

          val body = contentAsString(result)

          body must include("Scoped Contractor")
          body must include("scoped@example.com")
          body must not include email
          body must include(
            routes.ManageCisReturnController.onExitWithId(flowId).url
          )

          val requestCaptor =
            org.mockito.ArgumentCaptor.forClass(classOf[GetMonthlyReturnForEditRequest])

          verify(mockService)
            .retrieveMonthlyReturnForEditDetails(
              requestCaptor.capture()
            )(
              any[HeaderCarrier]
            )

          requestCaptor.getValue.instanceId mustBe "2"
          requestCaptor.getValue.taxYear mustBe 2024
          requestCaptor.getValue.taxMonth mustBe 3

          val answersCaptor =
            org.mockito.ArgumentCaptor.forClass(classOf[UserAnswers])

          val idCaptor =
            org.mockito.ArgumentCaptor.forClass(classOf[String])

          verify(mockService)
            .completeSubmissionJourney(
              answersCaptor.capture(),
              idCaptor.capture()
            )(
              any[HeaderCarrier]
            )

          idCaptor.getValue mustBe id
          answersCaptor.getValue.get(SubmissionConfirmationCachePage(id)).isDefined mustBe true
          answersCaptor.getValue.get(SubmissionConfirmationCachePage) mustBe None

          verify(mockService, never())
            .getSchemeEmail(any[String])(any[HeaderCarrier])
        }
      }

      "must use the ID-scoped confirmation cache without calling the monthly return service" in {

        val cache = SubmissionConfirmationCache(
          periodEnd = "March 2024",
          contractorName = Some("Cached Scoped Contractor"),
          email = "cached@example.com",
          submittedTime = "8:46am",
          submittedDate = "6 January 2017"
        )

        val userAnswers = scopedAnswers
          .setOrException(SubmissionConfirmationCachePage(id), cache)

        val mockService = mock[MonthlyReturnService]

        val app = applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService)
          )
          .build()

        running(app) {
          val request = FakeRequest(
            GET,
            routes.SubmittedNoReceiptController.onPageLoadWithId(flowId).url
          )

          val result = route(app, request).value

          status(result) mustBe OK

          val body = contentAsString(result)

          body must include("Cached Scoped Contractor")
          body must include("cached@example.com")
          body must include(
            routes.ManageCisReturnController.onExitWithId(flowId).url
          )

          verifyNoInteractions(mockService)
        }
      }

      "must redirect to Journey Recovery when the ID-scoped payment date is missing" in {

        val userAnswers = scopedAnswers
          .remove(DateConfirmPaymentsPage(id))
          .success
          .value

        val mockService = mock[MonthlyReturnService]

        val app = applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService)
          )
          .build()

        running(app) {
          val request = FakeRequest(
            GET,
            routes.SubmittedNoReceiptController.onPageLoadWithId(flowId).url
          )

          val result = route(app, request).value

          status(result) mustBe SEE_OTHER
          redirectLocation(result).value mustBe
            controllers.routes.JourneyRecoveryController.onPageLoad().url

          verifyNoInteractions(mockService)
        }
      }
    }
  }
}
