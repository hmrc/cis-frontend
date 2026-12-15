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
import controllers.routes
import forms.monthlyreturns.ConfirmSubcontractorRemovalFormProvider
import models.monthlyreturns.{DeleteMonthlyReturnItemRequest, SelectedSubcontractor}
import models.{CheckMode, Mode, NormalMode, ReturnType, UserAnswers}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import models.amend.AmendmentDetails
import pages.amend.*
import pages.finalvalidations.MonthlyFinalValidationContinuationPage
import pages.monthlyreturns.*
import pages.submission.ResubmissionIdPage
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.MonthlyReturnService
import uk.gov.hmrc.http.HeaderCarrier
import views.html.monthlyreturns.ConfirmSubcontractorRemovalView

import java.util.UUID
import java.time.LocalDate
import scala.concurrent.Future

class ConfirmSubcontractorRemovalControllerSpec extends SpecBase with MockitoSugar {

  private val formProvider = new ConfirmSubcontractorRemovalFormProvider()
  private val form         = formProvider()

  private val index             = 1
  private val subcontractorName = "TyneWear Ltd"
  private val subcontractorId   = 123L

  private def routeGet(mode: Mode) =
    controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController.onPageLoad(mode, index).url

  private def routePost(mode: Mode) =
    controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController.onSubmit(mode, index).url

  private def uaWithSubcontractor: UserAnswers =
    emptyUserAnswers
      .setOrException(CisIdPage, "abc-123")
      .setOrException(ReturnTypePage, ReturnType.MonthlyStandardReturn)
      .setOrException(DateConfirmPaymentsPage, LocalDate.of(2025, 1, 1))
      .setOrException(
        SelectedSubcontractorPage(index),
        SelectedSubcontractor(
          id = subcontractorId,
          name = subcontractorName,
          totalPaymentsMade = Some(BigDecimal(100)),
          costOfMaterials = Some(BigDecimal(50)),
          totalTaxDeducted = Some(BigDecimal(10))
        )
      )

  // Multi-tab
  private val flowId       = UUID.fromString("123e4567-e89b-12d3-a456-426614174000")
  private val subJourneyId = flowId.toString

  private def routePostWithId(mode: Mode) =
    controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
      .onSubmitWithId(flowId, mode, index)
      .url

  private def uaWithScopedSubcontractor: UserAnswers =
    emptyUserAnswers
      .setOrException(CisIdPage(subJourneyId), "abc-123")
      .setOrException(ReturnTypePage(subJourneyId), ReturnType.MonthlyAmendedStandardReturn)
      .setOrException(DateConfirmPaymentsPage(subJourneyId), LocalDate.of(2025, 1, 1))
      .setOrException(
        SelectedSubcontractorForFlowPage(subJourneyId, index),
        SelectedSubcontractor(
          id = subcontractorId,
          name = subcontractorName,
          totalPaymentsMade = Some(BigDecimal(100)),
          costOfMaterials = Some(BigDecimal(50)),
          totalTaxDeducted = Some(BigDecimal(10))
        )
      )
      .setOrException(
        WhichSubcontractorsToAddPage(subJourneyId),
        Set(subcontractorId.toString)
      )
      .setOrException(
        MonthlyFinalValidationContinuationPage(subJourneyId),
        CheckMode.toString
      )

  "ConfirmSubcontractorRemoval Controller" - {

    "must return OK and the correct view for a GET" in {
      val application =
        applicationBuilder(userAnswers = Some(uaWithSubcontractor)).build()

      running(application) {
        val request = FakeRequest(GET, routeGet(NormalMode))

        val result = route(application, request).value

        val view = application.injector.instanceOf[ConfirmSubcontractorRemovalView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, subcontractorName, index)(
          request,
          messages(application)
        ).toString
      }
    }

    "must redirect to SubcontractorDetailsAdded after Final Validation when 'No' is submitted and persist the answer" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val ua = uaWithSubcontractor.setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(CheckMode)
            .url

        verify(mockSessionRepository).set(any())
      }
    }

    "must redirect to Journey Recovery when 'No' is submitted without Final Validation continuation" in {
      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(uaWithSubcontractor))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "false")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockSessionRepository).set(any())
      }
    }

    "must call delete service, remove subcontractor from answers, and redirect to SelectSubcontractors when 'Yes' is submitted" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val application =
        applicationBuilder(userAnswers = Some(uaWithSubcontractor))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SelectSubcontractorsController.onPageLoad(None).url

        verify(mockMonthlyReturnService).deleteMonthlyReturnItem(
          eqTo(
            DeleteMonthlyReturnItemRequest(
              instanceId = "abc-123",
              taxYear = 2025,
              taxMonth = 1,
              subcontractorId = subcontractorId,
              amendment = "N"
            )
          )
        )(any[HeaderCarrier])

        verify(mockSessionRepository, atLeastOnce()).set(any())
      }
    }

    "must redirect to WhatDoYouWantToAmendStandard when last subcontractor is removed during a resubmission amendment" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val uaAmendment = uaWithSubcontractor
        .setOrException(ReturnTypePage, ReturnType.MonthlyAmendedStandardReturn)
        .setOrException(
          AmendmentDetailsPage,
          AmendmentDetails(
            instanceId = "abc-123",
            taxYear = 2025,
            taxMonth = 1,
            contractorName = "Test Co",
            originalReturnType = ReturnType.MonthlyAmendedStandardReturn,
            acceptedTime = None
          )
        )
        .setOrException(ResubmissionIdPage, 1L)

      val application =
        applicationBuilder(userAnswers = Some(uaAmendment))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.amend.routes.WhatDoYouWantToAmendStandardController.onPageLoad().url
      }
    }

    "must redirect to WhatDoYouWantToAmendStandard when last subcontractor is removed during any amendment (without prior submission)" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val uaAmendmentNoResubmission = uaWithSubcontractor
        .setOrException(ReturnTypePage, ReturnType.MonthlyAmendedStandardReturn)
        .setOrException(
          AmendmentDetailsPage,
          AmendmentDetails(
            instanceId = "abc-123",
            taxYear = 2025,
            taxMonth = 1,
            contractorName = "Test Co",
            originalReturnType = ReturnType.MonthlyAmendedStandardReturn,
            acceptedTime = None
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(uaAmendmentNoResubmission))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.amend.routes.WhatDoYouWantToAmendStandardController.onPageLoad().url
      }
    }

    "must redirect to WhatDoYouWantToAmendStandard when last subcontractor is removed for amended standard return type even without AmendmentDetails" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val uaAmendedStandardReturnTypeOnly = uaWithSubcontractor
        .setOrException(ReturnTypePage, ReturnType.MonthlyAmendedStandardReturn)

      val application =
        applicationBuilder(userAnswers = Some(uaAmendedStandardReturnTypeOnly))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.amend.routes.WhatDoYouWantToAmendStandardController.onPageLoad().url
      }
    }

    "must redirect to SelectSubcontractors (not WhatDoYouWantToAmendStandard) when last subcontractor is removed for an amended nil return" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val uaAmendedNilReturn = uaWithSubcontractor
        .setOrException(ReturnTypePage, ReturnType.MonthlyAmendedNilReturn)
        .setOrException(
          AmendmentDetailsPage,
          AmendmentDetails(
            instanceId = "abc-123",
            taxYear = 2025,
            taxMonth = 1,
            contractorName = "Test Co",
            originalReturnType = ReturnType.MonthlyAmendedNilReturn,
            acceptedTime = None
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(uaAmendedNilReturn))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SelectSubcontractorsController.onPageLoad(None).url
      }
    }

    "must redirect to WhatDoYouWantToAmendStandard when AmendmentDetails originalReturnType is standard even if ReturnType is not amended" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val uaAmendmentDetailsOnly = uaWithSubcontractor
        .setOrException(
          AmendmentDetailsPage,
          AmendmentDetails(
            instanceId = "abc-123",
            taxYear = 2025,
            taxMonth = 1,
            contractorName = "Test Co",
            originalReturnType = ReturnType.MonthlyAmendedStandardReturn,
            acceptedTime = None
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(uaAmendmentDetailsOnly))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.amend.routes.WhatDoYouWantToAmendStandardController.onPageLoad().url
      }
    }

    "must call delete service and redirect to SubcontractorDetailsAdded after Final Validation when 'Yes' is submitted and subcontractors remain" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val uaWithTwoSubcontractors =
        uaWithSubcontractor
          .setOrException(MonthlyFinalValidationContinuationPage, CheckMode.toString)
          .set(
            SelectedSubcontractorPage(2),
            SelectedSubcontractor(
              id = 999L,
              name = "Another Ltd",
              totalPaymentsMade = Some(BigDecimal(200)),
              costOfMaterials = Some(BigDecimal(0)),
              totalTaxDeducted = Some(BigDecimal(20))
            )
          )
          .success
          .value

      val application =
        applicationBuilder(userAnswers = Some(uaWithTwoSubcontractors))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(CheckMode)
            .url

        verify(mockMonthlyReturnService).deleteMonthlyReturnItem(any())(any[HeaderCarrier])
        verify(mockSessionRepository, atLeastOnce()).set(any())
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {
      val application =
        applicationBuilder(userAnswers = Some(uaWithSubcontractor)).build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(NormalMode))
            .withFormUrlEncodedBody("value" -> "")

        val boundForm = form.bind(Map("value" -> ""))

        val view = application.injector.instanceOf[ConfirmSubcontractorRemovalView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode, subcontractorName, index)(
          request,
          messages(application)
        ).toString
      }
    }

    "must redirect to Journey Recovery for a GET if subcontractor is missing for the index" in {
      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, routeGet(NormalMode))
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if subcontractor is missing for the index" in {
      val application =
        applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(NormalMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery when delete payload cannot be built (case None)" in {
      val uaMissingPayloadBits =
        emptyUserAnswers
          .set(
            SelectedSubcontractorPage(index),
            SelectedSubcontractor(
              id = subcontractorId,
              name = subcontractorName,
              totalPaymentsMade = Some(BigDecimal(100)),
              costOfMaterials = Some(BigDecimal(50)),
              totalTaxDeducted = Some(BigDecimal(10))
            )
          )
          .success
          .value

      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      val application =
        applicationBuilder(userAnswers = Some(uaMissingPayloadBits))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to System Error when delete service fails (recover redirect)" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val application =
        applicationBuilder(userAnswers = Some(uaWithSubcontractor))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.routes.SystemErrorController.onPageLoad().url
      }
    }

    "must redirect to scoped WhatDoYouWantToAmendStandard when the last subcontractor is removed during an amended standard return" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.unit)

      val otherId = UUID.randomUUID().toString

      val selectedSubcontractor = SelectedSubcontractor(
        id = subcontractorId,
        name = subcontractorName,
        totalPaymentsMade = Some(BigDecimal(100)),
        costOfMaterials = Some(BigDecimal(50)),
        totalTaxDeducted = Some(BigDecimal(10))
      )

      val ua = uaWithScopedSubcontractor
        .setOrException(
          SelectedSubcontractorForFlowPage(otherId, index),
          selectedSubcontractor
        )
        .setOrException(
          WhichSubcontractorsToAddPage(otherId),
          Set(subcontractorId.toString)
        )
        .setOrException(
          SelectedSubcontractorPage(index),
          selectedSubcontractor
        )
        .setOrException(
          WhichSubcontractorsToAddPage,
          Set(subcontractorId.toString)
        )
        .setOrException(CisIdPage, "legacy-cis-id")
        .setOrException(DateConfirmPaymentsPage, LocalDate.of(2025, 6, 1))
        .setOrException(ReturnTypePage, ReturnType.MonthlyStandardReturn)

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routePostWithId(CheckMode))
          .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.amend.routes.WhatDoYouWantToAmendStandardController
            .onPageLoadWithId(flowId)
            .url

        verify(mockMonthlyReturnService).deleteMonthlyReturnItem(
          eqTo(
            DeleteMonthlyReturnItemRequest(
              instanceId = "abc-123",
              taxYear = 2025,
              taxMonth = 1,
              subcontractorId = subcontractorId,
              amendment = "Y"
            )
          )
        )(any[HeaderCarrier])

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(SelectedSubcontractorForFlowPage(subJourneyId, index)) mustBe None
        savedAnswers.get(WhichSubcontractorsToAddPage(subJourneyId)) mustBe Some(Set.empty[String])
        savedAnswers.get(ConfirmSubcontractorRemovalForFlowPage(subJourneyId, index)) mustBe Some(true)
        savedAnswers.get(DateConfirmPaymentsPage(subJourneyId)) mustBe Some(LocalDate.of(2025, 1, 1))

        savedAnswers.get(SelectedSubcontractorForFlowPage(otherId, index)) mustBe Some(selectedSubcontractor)
        savedAnswers.get(WhichSubcontractorsToAddPage(otherId)) mustBe Some(Set(subcontractorId.toString))

        savedAnswers.get(SelectedSubcontractorPage(index)) mustBe Some(selectedSubcontractor)
        savedAnswers.get(WhichSubcontractorsToAddPage) mustBe Some(Set(subcontractorId.toString))
      }
    }

    "must update scoped subcontractor selection and redirect to scoped SubcontractorDetailsAdded when subcontractors remain" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.unit)

      val remainingSubcontractor = SelectedSubcontractor(
        id = 999L,
        name = "Another Ltd",
        totalPaymentsMade = Some(BigDecimal(200)),
        costOfMaterials = Some(BigDecimal(0)),
        totalTaxDeducted = Some(BigDecimal(20))
      )

      val ua = uaWithScopedSubcontractor
        .setOrException(
          SelectedSubcontractorForFlowPage(subJourneyId, 2),
          remainingSubcontractor
        )
        .setOrException(
          WhichSubcontractorsToAddPage(subJourneyId),
          Set(subcontractorId.toString, "999")
        )

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routePostWithId(CheckMode))
          .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidationWithId(flowId, CheckMode)
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(mockSessionRepository).set(captor.capture())

        val savedAnswers = captor.getValue

        savedAnswers.get(SelectedSubcontractorForFlowPage(subJourneyId, index)) mustBe None
        savedAnswers.get(SelectedSubcontractorForFlowPage(subJourneyId, 2)) mustBe Some(remainingSubcontractor)
        savedAnswers.get(WhichSubcontractorsToAddPage(subJourneyId)) mustBe Some(Set("999"))
        savedAnswers.get(MonthlyFinalValidationContinuationPage(subJourneyId)) mustBe Some(CheckMode.toString)
      }
    }

    Seq(
      ReturnType.MonthlyStandardReturn,
      ReturnType.MonthlyAmendedNilReturn
    ).foreach { returnType =>
      s"must redirect to scoped SelectSubcontractors when the last subcontractor is removed for $returnType" in {
        val mockSessionRepository    = mock[SessionRepository]
        val mockMonthlyReturnService = mock[MonthlyReturnService]

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
          .thenReturn(Future.unit)

        val ua = uaWithScopedSubcontractor
          .setOrException(ReturnTypePage(subJourneyId), returnType)
          .remove(WhichSubcontractorsToAddPage(subJourneyId))
          .get

        val application =
          applicationBuilder(userAnswers = Some(ua))
            .configure("features.multi-tab-enabled" -> true)
            .overrides(
              bind[SessionRepository].toInstance(mockSessionRepository),
              bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
            )
            .build()

        running(application) {
          val request = FakeRequest(POST, routePostWithId(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            controllers.monthlyreturns.routes.SelectSubcontractorsController
              .onPageLoadWithId(flowId, None)
              .url

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(captor.capture())

          val savedAnswers = captor.getValue

          savedAnswers.get(WhichSubcontractorsToAddPage(subJourneyId)) mustBe Some(Set.empty[String])
          savedAnswers.get(SelectedSubcontractorForFlowPage(subJourneyId, index)) mustBe None
        }
      }
    }

    "must redirect to SystemError without saving scoped answers when delete service fails" in {
      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val application =
        applicationBuilder(userAnswers = Some(uaWithScopedSubcontractor))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routePostWithId(CheckMode))
          .withFormUrlEncodedBody("value" -> "true")

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.routes.SystemErrorController.onPageLoad().url

        verify(mockSessionRepository, never()).set(any[UserAnswers])
      }
    }

    Seq(
      "missing"   -> None,
      "populated" -> Some(Set("123", "999")),
      "empty"     -> Some(Set.empty[String]),
      "stale"     -> Some(Set("123"))
    ).foreach { case (description, cachedSelection) =>
      s"must invalidate $description cached subcontractor selection after successful removal" in {

        val mockSessionRepository    = mock[SessionRepository]
        val mockMonthlyReturnService = mock[MonthlyReturnService]

        when(mockSessionRepository.set(any()))
          .thenReturn(Future.successful(true))

        when(mockMonthlyReturnService.deleteMonthlyReturnItem(any())(any[HeaderCarrier]))
          .thenReturn(Future.successful(()))

        val remainingSubcontractor = SelectedSubcontractor(
          id = 999L,
          name = "Another Ltd",
          totalPaymentsMade = Some(BigDecimal(200)),
          costOfMaterials = Some(BigDecimal(50)),
          totalTaxDeducted = Some(BigDecimal(30))
        )

        val baseAnswers = uaWithSubcontractor
          .setOrException(IsResumedMonthlyReturnPage, true)
          .setOrException(
            MonthlyFinalValidationContinuationPage,
            CheckMode.toString
          )
          .setOrException(
            SelectedSubcontractorPage(2),
            remainingSubcontractor
          )

        val ua = cachedSelection match {
          case Some(ids) =>
            baseAnswers.setOrException(WhichSubcontractorsToAddPage, ids)

          case None =>
            baseAnswers
        }

        val application = applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> false)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

        running(application) {
          val request = FakeRequest(POST, routePost(CheckMode))
            .withFormUrlEncodedBody("value" -> "true")

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
              .onPageLoadAfterFinalValidation(CheckMode)
              .url

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(captor.capture())

          val savedAnswers = captor.getValue

          savedAnswers.get(WhichSubcontractorsToAddPage) mustBe None

          savedAnswers.get(SelectedSubcontractorPage(index)) mustBe None

          savedAnswers.get(SelectedSubcontractorPage(2)) mustBe
            Some(remainingSubcontractor)

          verify(mockMonthlyReturnService).deleteMonthlyReturnItem(
            eqTo(
              DeleteMonthlyReturnItemRequest(
                instanceId = "abc-123",
                taxYear = 2025,
                taxMonth = 1,
                subcontractorId = subcontractorId,
                amendment = "N"
              )
            )
          )(any[HeaderCarrier])
        }
      }
    }
  }
}
