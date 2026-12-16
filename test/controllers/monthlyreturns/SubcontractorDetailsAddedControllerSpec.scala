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

package controllers.monthlyreturns

import base.SpecBase
import models.ReturnType.{MonthlyAmendedStandardReturn, MonthlyStandardReturn}
import models.amend.AmendmentDetails
import models.{CheckMode, NormalMode, UserAnswers}
import models.monthlyreturns.SelectedSubcontractor
import org.mockito.ArgumentMatchers.{any, argThat}
import org.mockito.Mockito.*
import org.mockito.ArgumentCaptor
import org.scalatestplus.mockito.MockitoSugar
import pages.amend.AmendmentDetailsPage
import pages.finalvalidations.*
import pages.monthlyreturns.*
import play.api.data.Form
import play.twirl.api.Html
import views.html.monthlyreturns.SubcontractorDetailsAddedView
import play.api.inject.bind
import play.api.libs.json.{JsObject, Json}
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.MonthlyReturnService
import uk.gov.hmrc.http.HeaderCarrier

import java.util.UUID
import java.time.{Instant, LocalDate}
import scala.concurrent.Future

class SubcontractorDetailsAddedControllerSpec extends SpecBase with MockitoSugar {

  private val now: Instant = Instant.now
  private val flowId       = UUID.fromString("123e4567-e89b-12d3-a456-426614174000")
  private val subJourneyId = flowId.toString

  private def uaWithSubcontractors(subs: (Int, JsObject)*): UserAnswers =
    UserAnswers(
      id = userAnswersId,
      data = Json.obj(
        "cisId"               -> "1",
        "dateConfirmPayments" -> "2025-10-01",
        "subcontractors"      -> JsObject(subs.map { case (i, o) => i.toString -> o })
      ),
      lastUpdated = now
    )
      .setOrException(ReturnTypePage, MonthlyStandardReturn)
      .setOrException(MonthlyFinalValidationContinuationPage, NormalMode.toString)

  private def uaWithScopedSubcontractor: UserAnswers =
    UserAnswers(userAnswersId)
      .setOrException(CisIdPage(subJourneyId), "1")
      .setOrException(DateConfirmPaymentsPage(subJourneyId), LocalDate.of(2025, 10, 1))
      .setOrException(ReturnTypePage(subJourneyId), MonthlyStandardReturn)
      .setOrException(MonthlyFinalValidationContinuationPage(subJourneyId), NormalMode.toString)
      .setOrException(OriginalSubcontractorCountPage(subJourneyId), 3)
      .setOrException(
        SelectedSubcontractorForFlowPage(subJourneyId, 1),
        SelectedSubcontractor(
          1001L,
          "TyneWear Ltd",
          Some(BigDecimal(1000)),
          Some(BigDecimal(200)),
          Some(BigDecimal(200))
        )
      )

  private def completeSub(id: Long, name: String): JsObject =
    Json.obj(
      "id"                -> id,
      "name"              -> name,
      "totalPaymentsMade" -> 1000.00,
      "costOfMaterials"   -> 200.00,
      "totalTaxDeducted"  -> 200.00
    )

  private def incompleteSub(id: Long, name: String): JsObject =
    Json.obj(
      "id"   -> id,
      "name" -> name
    )

  private def stubIsEditable(service: MonthlyReturnService, editable: Boolean = true): Unit =
    when(service.isEditable(any[String], any[Int], any[Int], any[Boolean])(any[HeaderCarrier]))
      .thenReturn(Future.successful(editable))

  private def buildApp(
    ua: UserAnswers,
    monthlyReturnService: Option[MonthlyReturnService] = None,
    view: Option[SubcontractorDetailsAddedView] = None,
    sessionRepository: Option[SessionRepository] = None,
    multiTabEnabled: Boolean = false
  ) = {
    val base = applicationBuilder(userAnswers = Some(ua))
      .configure(
        "features.welsh-translation" -> false,
        "features.multi-tab-enabled" -> multiTabEnabled,
        "timeout-dialog.timeout"     -> 900,
        "timeout-dialog.countdown"   -> 120,
        "contact-frontend.serviceId" -> "cis-frontend",
        "host"                       -> "http://localhost"
      )

    val withService =
      monthlyReturnService
        .fold(base)(svc => base.overrides(bind[MonthlyReturnService].toInstance(svc)))

    val withView =
      view
        .fold(withService)(v => withService.overrides(bind[SubcontractorDetailsAddedView].toInstance(v)))

    sessionRepository
      .fold(withView)(repo => withView.overrides(bind[SessionRepository].toInstance(repo)))
      .build()
  }

  private def getUrl: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onPageLoad(NormalMode).url

  private def postUrl: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onSubmit(NormalMode).url

  private def getCheckUrl: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onPageLoad(CheckMode).url

  private def postCheckUrl: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onSubmit(CheckMode).url

  private def cancelUrl: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onCancelAmendment().url

  private def getUrlWithId: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onPageLoadWithId(flowId, NormalMode).url

  private def postUrlWithId: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onSubmitWithId(flowId, NormalMode).url

  private def getCheckUrlWithId: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onPageLoadWithId(flowId, CheckMode).url

  private def postCheckUrlWithId: String =
    controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onSubmitWithId(flowId, CheckMode).url

  "SubcontractorDetailsAddedController" - {

    "must return OK on GET when builder returns a view model" in {
      val ua  = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe OK
      }
    }

    "must return OK on GET in CheckMode when NormalMode Final Validation has completed" in {
      val ua = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .setOrException(OriginalSubcontractorCountPage, 3)
        .setOrException(AllSubcontractorDetailsAdded, true)

      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getCheckUrl)
        val result  = route(application, request).value

        status(result) mustBe OK
        contentAsString(result) must include(postCheckUrl)
      }
    }

    "must return OK on GET in NormalMode when CheckMode Final Validation has completed" in {
      val ua = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .setOrException(OriginalSubcontractorCountPage, 3)
        .setOrException(AllSubcontractorDetailsAdded, true)
        .setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)

      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe OK
        contentAsString(result) must include(postUrl)
      }
    }

    "must redirect to ReviewSubcontractorDetails on GET when a Final Validation draft exists" in {
      val ua  = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .setOrException(FinalValidationDraftIdPage, "draft-123")
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.finalvalidations.routes.ReviewSubcontractorDetailsController.onPageLoad().url
      }
    }

    "must redirect to JourneyRecovery on GET when Final Validation source and continuation are missing" in {
      val ua  = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .remove(MonthlyFinalValidationContinuationPage)
        .get
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must render page after Final Validation when continuation is valid" in {
      val ua  = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(
          GET,
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(NormalMode)
            .url
        )
        val result  = route(application, request).value

        status(result) mustBe OK
      }
    }

    "must redirect to JourneyRecovery after Final Validation when continuation is missing" in {
      val ua  = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .remove(MonthlyFinalValidationContinuationPage)
        .get
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(
          GET,
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(NormalMode)
            .url
        )
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must display cancel amendment link on GET when builder returns a view model with isAmendment = true" in {
      val ua  = uaWithSubcontractors(
        1 -> completeSub(1001L, "TyneWear Ltd")
      ).setOrException(ReturnTypePage, MonthlyAmendedStandardReturn)
        .set(AmendmentDetailsPage, AmendmentDetails("1", 2025, 1, "Test Contractor", MonthlyStandardReturn, None))
        .get
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe OK
        contentAsString(result) must include("Cancel amendment")
      }
    }

    "must redirect to SystemError on GET when builder returns None (no subcontractors)" in {
      val ua  = uaWithSubcontractors()
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.SystemErrorController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery on GET when resource is not editable" in {
      val ua  = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc, editable = false)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery on GET when required answers are missing" in {
      val ua          = UserAnswers(userAnswersId).setOrException(CisIdPage, "1")
      val application = buildApp(ua)

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must retain Yes when the user previously selected that they need to add more subcontractors" in {
      val ua =
        uaWithSubcontractors(
          1 -> completeSub(1001L, "TyneWear Ltd")
        )
          .set(AllSubcontractorDetailsAdded, false)
          .get

      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val mockView = mock[SubcontractorDetailsAddedView]

      when(
        mockView.apply(any(), any(), any(), any(), any())(any(), any())
      ).thenReturn(Html(""))

      val application = buildApp(
        ua,
        Some(svc),
        Some(mockView)
      )

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe OK

        verify(mockView).apply(
          argThat[Form[Boolean]](_.value.contains(true)),
          any(),
          any(),
          any(),
          any()
        )(any(), any())
      }
    }

    "must retain No when the user previously selected that they do not need to add more subcontractors" in {
      val ua =
        uaWithSubcontractors(
          1 -> completeSub(1001L, "TyneWear Ltd")
        )
          .set(AllSubcontractorDetailsAdded, true)
          .get

      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val mockView = mock[SubcontractorDetailsAddedView]

      when(
        mockView.apply(any(), any(), any(), any(), any())(any(), any())
      ).thenReturn(Html(""))

      val application = buildApp(
        ua,
        Some(svc),
        Some(mockView)
      )

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe OK

        verify(mockView).apply(
          argThat[Form[Boolean]](_.value.contains(false)),
          any(),
          any(),
          any(),
          any()
        )(any(), any())
      }
    }

    "must redirect to onPageLoad when submitting before Final Validation completes" in {
      val ua = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .remove(MonthlyFinalValidationContinuationPage)
        .get

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe getUrl
      }
    }

    "must return BadRequest on POST No when viewModel.hasIncomplete = true (incomplete error)" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd"),
        2 -> incompleteSub(1002L, "Incomplete Ltd")
      )

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe BAD_REQUEST
        contentAsString(result) must include(
          "You have not entered payment details for all of your selected subcontractors"
        )
      }
    }

    "must redirect to SystemError on POST when builder returns None" in {
      val ua = uaWithSubcontractors()

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.SystemErrorController.onPageLoad().url
      }
    }

    "must redirect to MRAR06 Standard on GET when in amendment mode and no subcontractors remain" in {
      val ua  = uaWithSubcontractors()
        .setOrException(ReturnTypePage, MonthlyAmendedStandardReturn)
        .set(AmendmentDetailsPage, AmendmentDetails("1", 2025, 1, "Test", MonthlyAmendedStandardReturn, None))
        .get
      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(ua, Some(svc))

      running(application) {
        val request = FakeRequest(GET, getUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.amend.routes.WhatDoYouWantToAmendStandardController
          .onPageLoad()
          .url
      }
    }

    "must redirect to MRAR06 Standard on POST when in amendment mode and no subcontractors remain" in {
      val ua = uaWithSubcontractors()
        .setOrException(ReturnTypePage, MonthlyAmendedStandardReturn)
        .set(AmendmentDetailsPage, AmendmentDetails("1", 2025, 1, "Test", MonthlyAmendedStandardReturn, None))
        .get

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.amend.routes.WhatDoYouWantToAmendStandardController
          .onPageLoad()
          .url
      }
    }

    "must return BadRequest on POST when form has errors (no value) and showYesNo is true" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "TyneWear Ltd")
      ).set(OriginalSubcontractorCountPage, 3).success.value

      val application = buildApp(ua)

      running(application) {
        val request = FakeRequest(POST, postUrl)
        val result  = route(application, request).value

        status(result) mustBe BAD_REQUEST
      }
    }

    "must redirect to SummarySubcontractorPayments on POST when all subcontractors already added (showYesNo is false)" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "TyneWear Ltd")
      ).set(OriginalSubcontractorCountPage, 1).success.value

      val application = buildApp(ua)

      running(application) {
        val request = FakeRequest(POST, postUrl)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SummarySubcontractorPaymentsController.onPageLoad().url
      }
    }

    "must return BadRequest on POST when all subcontractors already added but details are incomplete" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd"),
        2 -> incompleteSub(1002L, "Incomplete Ltd")
      ).set(OriginalSubcontractorCountPage, 2).success.value

      val application = buildApp(ua)

      running(application) {
        val request = FakeRequest(POST, postUrl)
        val result  = route(application, request).value

        status(result) mustBe BAD_REQUEST
        contentAsString(result) must include(
          messages(application)("monthlyreturns.subcontractorDetailsAdded.error.incomplete")
        )
      }
    }

    "must redirect on POST No when viewModel.hasIncomplete = false" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd"),
        2 -> completeSub(1002L, "Also Complete Ltd")
      )

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SummarySubcontractorPaymentsController
            .onPageLoad()
            .url
      }
    }

    "must redirect to SummarySubcontractorPayments on POST No in CheckMode when NormalMode Final Validation has completed" in {
      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val ua = uaWithSubcontractors(1 -> completeSub(1001L, "TyneWear Ltd"))
        .setOrException(OriginalSubcontractorCountPage, 3)
        .setOrException(AllSubcontractorDetailsAdded, true)

      val application = buildApp(ua, sessionRepository = Some(mockSessionRepository))

      running(application) {
        val request =
          FakeRequest(POST, postCheckUrl)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SummarySubcontractorPaymentsController
            .onPageLoad()
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(AllSubcontractorDetailsAdded) mustBe Some(true)
        savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some(NormalMode.toString)
      }
    }

    "must return 400 error on POST No when there are incomplete subcontractors" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd"),
        2 -> incompleteSub(1002L, "Incomplete Ltd")
      )

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe BAD_REQUEST
        contentAsString(result) must include(
          "You have not entered payment details for all of your selected subcontractors"
        )
      }
    }

    "must redirect on POST Yes when adding more subcontractors ReturnType = MonthlyAmendedStandardReturn" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd")
      ).set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value
        .set(OriginalSubcontractorCountPage, 3)
        .success
        .value

      val application = buildApp(ua)

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.amend.routes.WhichSubcontractorsToAddController.onPageLoad(NormalMode).url
      }
    }

    "must redirect on POST Yes when adding more subcontractors on a new standard return" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any[UserAnswers])).thenReturn(Future.successful(true))

      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd")
      ).set(ReturnTypePage, MonthlyStandardReturn)
        .success
        .value
        .set(pages.monthlyreturns.IsResumedMonthlyReturnPage, false)
        .success
        .value
        .set(OriginalSubcontractorCountPage, 3)
        .success
        .value

      val application = buildApp(ua, sessionRepository = Some(mockSessionRepository))

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SelectSubcontractorsController.onPageLoad(None).url

        val userAnswersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(userAnswersCaptor.capture())
        userAnswersCaptor.getValue.get(MonthlyFinalValidationContinuationPage) mustBe None
        userAnswersCaptor.getValue.get(AllSubcontractorDetailsAdded) mustBe Some(false)
        userAnswersCaptor.getValue.get(pages.monthlyreturns.IsResumedMonthlyReturnPage) mustBe Some(false)
      }
    }

    "must redirect on POST Yes when adding more subcontractors on a resumed standard return" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any[UserAnswers])).thenReturn(Future.successful(true))

      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "Complete Ltd")
      ).setOrException(pages.monthlyreturns.IsResumedMonthlyReturnPage, true)
        .setOrException(OriginalSubcontractorCountPage, 3)

      val application = buildApp(ua, sessionRepository = Some(mockSessionRepository))

      running(application) {
        val request =
          FakeRequest(POST, postUrl)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.amend.routes.WhichSubcontractorsToAddController.onPageLoad(NormalMode).url

        val userAnswersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(userAnswersCaptor.capture())
        userAnswersCaptor.getValue.get(MonthlyFinalValidationContinuationPage) mustBe None
        userAnswersCaptor.getValue.get(AllSubcontractorDetailsAdded) mustBe Some(false)
        userAnswersCaptor.getValue.get(pages.monthlyreturns.IsResumedMonthlyReturnPage) mustBe Some(true)
      }
    }

    "must redirect to confirm cancel amendment page when cancel amendment is selected" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "TyneWear Ltd")
      )

      val application = buildApp(ua)

      running(application) {
        val request = FakeRequest(GET, cancelUrl)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.amend.routes.ConfirmCancelAmendmentYesNoController.onPageLoad().url
      }
    }

    "must return OK on GET with ID when scoped Final Validation continuation exists" in {
      val ua  = uaWithScopedSubcontractor
      val svc = mock[MonthlyReturnService]

      stubIsEditable(svc)

      val application = buildApp(
        ua,
        monthlyReturnService = Some(svc),
        multiTabEnabled = true
      )

      running(application) {
        val request = FakeRequest(GET, getUrlWithId)
        val result  = route(application, request).value

        status(result) mustBe OK
        contentAsString(result) must include(postUrlWithId)
      }
    }

    "must redirect to scoped ReviewSubcontractorDetails when a scoped Final Validation draft exists" in {
      val ua = uaWithScopedSubcontractor
        .setOrException(FinalValidationDraftIdPage(subJourneyId), "draft-123")

      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(
        ua,
        monthlyReturnService = Some(svc),
        multiTabEnabled = true
      )

      running(application) {
        val request = FakeRequest(GET, getUrlWithId)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.finalvalidations.routes.ReviewSubcontractorDetailsController.onPageLoadWithId(flowId).url
      }
    }

    "must redirect to scoped onPageLoad when submitting before Final Validation completes with ID" in {
      val ua = uaWithScopedSubcontractor
        .remove(MonthlyFinalValidationContinuationPage(subJourneyId))
        .get
        .setOrException(MonthlyFinalValidationContinuationPage, NormalMode.toString)

      val application = buildApp(
        ua,
        multiTabEnabled = true
      )

      running(application) {
        val request =
          FakeRequest(POST, postUrlWithId)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe getUrlWithId
      }
    }

    "must save scoped AllSubcontractorDetailsAdded and redirect to scoped summary on POST No" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val ua = uaWithScopedSubcontractor
        .setOrException(AllSubcontractorDetailsAdded, false)

      val application = buildApp(
        ua,
        sessionRepository = Some(mockSessionRepository),
        multiTabEnabled = true
      )

      running(application) {
        val request =
          FakeRequest(POST, postUrlWithId)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SummarySubcontractorPaymentsController
            .onPageLoadWithId(flowId)
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(AllSubcontractorDetailsAdded(subJourneyId)) mustBe Some(true)
        savedAnswers.get(AllSubcontractorDetailsAdded) mustBe Some(false)
        savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe Some(NormalMode.toString)
      }
    }

    "must clear scoped Final Validation continuation and redirect to scoped SelectSubcontractors on POST Yes" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val ua = uaWithScopedSubcontractor
        .setOrException(IsResumedMonthlyReturnPage(subJourneyId), false)
        .setOrException(MonthlyFinalValidationContinuationPage, "CheckMode")
        .setOrException(AllSubcontractorDetailsAdded, true)

      val application = buildApp(
        ua,
        sessionRepository = Some(mockSessionRepository),
        multiTabEnabled = true
      )

      running(application) {
        val request =
          FakeRequest(POST, postUrlWithId)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SelectSubcontractorsController
            .onPageLoadWithId(flowId, None)
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe None
        savedAnswers.get(AllSubcontractorDetailsAdded(subJourneyId)) mustBe Some(false)
        savedAnswers.get(IsResumedMonthlyReturnPage(subJourneyId)) mustBe Some(false)

        savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some("CheckMode")
        savedAnswers.get(AllSubcontractorDetailsAdded) mustBe Some(true)
      }
    }

    "must return OK on GET with ID in CheckMode when NormalMode Final Validation has completed" in {
      val ua = uaWithScopedSubcontractor
        .setOrException(AllSubcontractorDetailsAdded(subJourneyId), true)

      val svc = mock[MonthlyReturnService]

      stubIsEditable(svc)

      val application = buildApp(
        ua,
        monthlyReturnService = Some(svc),
        multiTabEnabled = true
      )

      running(application) {
        val request = FakeRequest(GET, getCheckUrlWithId)
        val result  = route(application, request).value

        status(result) mustBe OK
        contentAsString(result) must include(postCheckUrlWithId)
      }
    }

    // Multi-tab
    "must redirect to scoped summary on POST No in CheckMode when NormalMode Final Validation has completed" in {
      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val ua = uaWithScopedSubcontractor
        .setOrException(AllSubcontractorDetailsAdded(subJourneyId), true)
        .setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)
        .setOrException(AllSubcontractorDetailsAdded, false)

      val application = buildApp(
        ua,
        sessionRepository = Some(mockSessionRepository),
        multiTabEnabled = true
      )

      running(application) {
        val request =
          FakeRequest(POST, postCheckUrlWithId)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SummarySubcontractorPaymentsController
            .onPageLoadWithId(flowId)
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(AllSubcontractorDetailsAdded(subJourneyId)) mustBe Some(true)
        savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe Some(NormalMode.toString)

        savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some(CheckMode.toString)
        savedAnswers.get(AllSubcontractorDetailsAdded) mustBe Some(false)
      }
    }

    "must redirect to Journey Recovery on GET with ID in CheckMode when scoped Final Validation continuation is missing" in {
      val ua = uaWithScopedSubcontractor
        .remove(MonthlyFinalValidationContinuationPage(subJourneyId))
        .get
        .setOrException(MonthlyFinalValidationContinuationPage, NormalMode.toString)

      val svc = mock[MonthlyReturnService]

      stubIsEditable(svc)

      val application = buildApp(
        ua,
        monthlyReturnService = Some(svc),
        multiTabEnabled = true
      )

      running(application) {
        val request = FakeRequest(GET, getCheckUrlWithId)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to scoped onPageLoad on POST in CheckMode when an active scoped Final Validation draft exists" in {
      val mockSessionRepository = mock[SessionRepository]

      val ua = uaWithScopedSubcontractor
        .setOrException(FinalValidationDraftIdPage(subJourneyId), "draft-123")

      val application = buildApp(
        ua,
        sessionRepository = Some(mockSessionRepository),
        multiTabEnabled = true
      )

      running(application) {
        val request =
          FakeRequest(POST, postCheckUrlWithId)
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe getCheckUrlWithId

        verify(mockSessionRepository, never()).set(any[UserAnswers])
      }
    }

    "must clear scoped Final Validation continuation and redirect to scoped SelectSubcontractors on POST Yes in CheckMode" in {
      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      val ua = uaWithScopedSubcontractor
        .setOrException(IsResumedMonthlyReturnPage(subJourneyId), false)
        .setOrException(AllSubcontractorDetailsAdded(subJourneyId), true)
        .setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)

      val application = buildApp(
        ua,
        sessionRepository = Some(mockSessionRepository),
        multiTabEnabled = true
      )

      running(application) {
        val request =
          FakeRequest(POST, postCheckUrlWithId)
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SelectSubcontractorsController
            .onPageLoadWithId(flowId, None)
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe None
        savedAnswers.get(AllSubcontractorDetailsAdded(subJourneyId)) mustBe Some(false)
        savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some(CheckMode.toString)
      }
    }

    // Multi-tab
    "must redirect to scoped confirm cancel amendment page when cancel amendment is selected with ID" in {
      val ua = uaWithScopedSubcontractor
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)

      val application = buildApp(ua, multiTabEnabled = true)

      running(application) {
        val request = FakeRequest(
          GET,
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onCancelAmendmentWithId(flowId)
            .url
        )

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.amend.routes.ConfirmCancelAmendmentYesNoController
            .onPageLoadWithId(flowId)
            .url
      }
    }

    "must redirect to scoped MRAR06 Standard on GET when in amendment mode and no subcontractors remain" in {
      val ua = uaWithScopedSubcontractor
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
        .remove(SelectedSubcontractorForFlowPage(subJourneyId, 1))
        .get

      val svc = mock[MonthlyReturnService]
      stubIsEditable(svc)

      val application = buildApp(
        ua,
        monthlyReturnService = Some(svc),
        multiTabEnabled = true
      )

      running(application) {
        val request = FakeRequest(GET, getUrlWithId)
        val result  = route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.amend.routes.WhatDoYouWantToAmendStandardController
            .onPageLoadWithId(flowId)
            .url
      }
    }

    "must redirect to scoped MRAR06 Standard on POST when in amendment mode and no subcontractors remain" in {
      val ua = uaWithScopedSubcontractor
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
        .remove(SelectedSubcontractorForFlowPage(subJourneyId, 1))
        .get

      val application = buildApp(
        ua,
        multiTabEnabled = true
      )

      running(application) {
        val request = FakeRequest(POST, postUrlWithId)
          .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.amend.routes.WhatDoYouWantToAmendStandardController
            .onPageLoadWithId(flowId)
            .url
      }
    }

    Seq(NormalMode, CheckMode).foreach { mode =>
      s"must redirect to scoped WhichSubcontractorsToAdd on POST Yes for a resumed standard return in $mode" in {
        val mockSessionRepository = mock[SessionRepository]

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        val otherId = UUID.randomUUID().toString

        val ua = uaWithScopedSubcontractor
          .setOrException(IsResumedMonthlyReturnPage(subJourneyId), true)
          .setOrException(MonthlyFinalValidationContinuationPage(subJourneyId), mode.toString)
          .setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)
          .setOrException(MonthlyFinalValidationContinuationPage(otherId), NormalMode.toString)
          .setOrException(AllSubcontractorDetailsAdded, true)
          .setOrException(AllSubcontractorDetailsAdded(otherId), true)
          .setOrException(IsResumedMonthlyReturnPage, false)

        val application = buildApp(
          ua,
          sessionRepository = Some(mockSessionRepository),
          multiTabEnabled = true
        )

        running(application) {
          val request = FakeRequest(
            POST,
            controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
              .onSubmitWithId(flowId, mode)
              .url
          ).withFormUrlEncodedBody("value" -> "true")

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            controllers.amend.routes.WhichSubcontractorsToAddController
              .onPageLoadWithId(flowId, mode)
              .url

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(captor.capture())

          val savedAnswers = captor.getValue

          savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe None
          savedAnswers.get(AllSubcontractorDetailsAdded(subJourneyId)) mustBe Some(false)
          savedAnswers.get(IsResumedMonthlyReturnPage(subJourneyId)) mustBe Some(true)

          savedAnswers.get(DateConfirmPaymentsPage(subJourneyId)) mustBe
            Some(LocalDate.of(2025, 10, 1))

          // Legacy answers remain unchanged
          savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some(CheckMode.toString)
          savedAnswers.get(AllSubcontractorDetailsAdded) mustBe Some(true)
          savedAnswers.get(IsResumedMonthlyReturnPage) mustBe Some(false)

          // Other journey answers remain unchanged
          savedAnswers.get(MonthlyFinalValidationContinuationPage(otherId)) mustBe Some(NormalMode.toString)
          savedAnswers.get(AllSubcontractorDetailsAdded(otherId)) mustBe Some(true)
        }
      }
    }

    Seq(NormalMode, CheckMode).foreach { mode =>
      s"must redirect to scoped WhichSubcontractorsToAdd on POST Yes for an amended standard return in $mode" in {
        val mockSessionRepository = mock[SessionRepository]

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        val otherId = UUID.randomUUID().toString

        val ua = uaWithScopedSubcontractor
          .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
          .setOrException(MonthlyFinalValidationContinuationPage(subJourneyId), mode.toString)
          .setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)
          .setOrException(MonthlyFinalValidationContinuationPage(otherId), NormalMode.toString)
          .setOrException(AllSubcontractorDetailsAdded, true)
          .setOrException(AllSubcontractorDetailsAdded(otherId), true)
          .setOrException(ReturnTypePage, MonthlyStandardReturn)

        val application = buildApp(
          ua,
          sessionRepository = Some(mockSessionRepository),
          multiTabEnabled = true
        )

        running(application) {
          val request = FakeRequest(
            POST,
            controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
              .onSubmitWithId(flowId, mode)
              .url
          ).withFormUrlEncodedBody("value" -> "true")

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            controllers.amend.routes.WhichSubcontractorsToAddController
              .onPageLoadWithId(flowId, mode)
              .url

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(captor.capture())

          val savedAnswers = captor.getValue

          savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe None
          savedAnswers.get(AllSubcontractorDetailsAdded(subJourneyId)) mustBe Some(false)
          savedAnswers.get(ReturnTypePage(subJourneyId)) mustBe Some(MonthlyAmendedStandardReturn)

          savedAnswers.get(DateConfirmPaymentsPage(subJourneyId)) mustBe
            Some(LocalDate.of(2025, 10, 1))

          // Legacy answers remain unchanged
          savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some(CheckMode.toString)
          savedAnswers.get(AllSubcontractorDetailsAdded) mustBe Some(true)
          savedAnswers.get(ReturnTypePage) mustBe Some(MonthlyStandardReturn)

          // Other journey answers remain unchanged
          savedAnswers.get(MonthlyFinalValidationContinuationPage(otherId)) mustBe Some(NormalMode.toString)
          savedAnswers.get(AllSubcontractorDetailsAdded(otherId)) mustBe Some(true)
        }
      }
    }
  }
}
