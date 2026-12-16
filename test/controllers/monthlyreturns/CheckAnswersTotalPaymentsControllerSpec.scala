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
import models.{NormalMode, UserAnswers}
import models.monthlyreturns.{SelectedSubcontractor, UpdateMonthlyReturnItemRequest}
import models.ReturnType.{MonthlyAmendedStandardReturn, MonthlyStandardReturn}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{never, verify, when}
import org.scalatestplus.mockito.MockitoSugar
import pages.finalvalidations.*
import pages.monthlyreturns.*
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.{MonthlyReturnItemPayloadBuilder, MonthlyReturnService}
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import viewmodels.checkAnswers.monthlyreturns.CheckAnswersTotalPaymentsViewModel
import views.html.monthlyreturns.CheckAnswersTotalPaymentsView
import services.MonthlyReturnItemPayloadBuilderImpl

import java.time.LocalDate
import java.util.UUID
import scala.concurrent.Future

class CheckAnswersTotalPaymentsControllerSpec extends SpecBase with MockitoSugar {

  given HeaderCarrier = HeaderCarrier()

  private val index        = 1
  private val flowId       = UUID.fromString("123e4567-e89b-12d3-a456-426614174000")
  private val subJourneyId = flowId.toString

  private val subcontractor = SelectedSubcontractor(
    id = 1,
    name = "TyneWear Ltd",
    totalPaymentsMade = Some(BigDecimal("1200")),
    costOfMaterials = Some(BigDecimal("500")),
    totalTaxDeducted = Some(BigDecimal("240"))
  )

  "CheckAnswersTotalPayments Controller" - {

    "GET must return OK and the correct view" in {
      val ua          = userAnswersWithCisId.set(SelectedSubcontractorPage(index), subcontractor).success.value
      val application = applicationBuilder(userAnswers = Some(ua)).build()

      running(application) {
        val request = FakeRequest(GET, routes.CheckAnswersTotalPaymentsController.onPageLoad(index).url)

        val result = route(application, request).value
        val view   = application.injector.instanceOf[CheckAnswersTotalPaymentsView]

        val expectedVm = CheckAnswersTotalPaymentsViewModel.fromModel(subcontractor)

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(expectedVm, index)(request, messages(application)).toString
      }
    }

    "GET must redirect to JourneyRecovery when subcontractor is missing" in {
      val application = applicationBuilder(userAnswers = Some(userAnswersWithCisId)).build()

      running(application) {
        val request = FakeRequest(GET, routes.CheckAnswersTotalPaymentsController.onPageLoad(index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "POST must redirect to JourneyRecovery when payloadBuilder returns None" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      when(mockBuilder.build(any[UserAnswers], any[Int])) thenReturn None

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmit(index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockService, never).updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier])
      }
    }

    "POST must call MonthlyReturnService and redirect to SubcontractorDetailsAdded on success" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val payload = UpdateMonthlyReturnItemRequest(
        instanceId = "i-123",
        taxYear = 2026,
        taxMonth = 3,
        subcontractorId = 1,
        subcontractorName = "TyneWear Ltd",
        totalPayments = "1,200.00",
        costOfMaterials = "500.00",
        totalDeducted = "240.00",
        amendment = "N"
      )

      when(mockBuilder.build(any[UserAnswers], any[Int])) thenReturn Some(payload)
      when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmit(index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.SubcontractorDetailsAddedController.onPageLoad(NormalMode).url

        val captor = ArgumentCaptor.forClass(classOf[UpdateMonthlyReturnItemRequest])
        verify(mockService).updateMonthlyReturnItem(captor.capture())(any[HeaderCarrier])
        captor.getValue mustBe payload
      }
    }

    "POST must redirect to SubcontractorDetailsAdded after Final Validation when continuation is valid" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val payload = UpdateMonthlyReturnItemRequest(
        instanceId = "i-123",
        taxYear = 2026,
        taxMonth = 3,
        subcontractorId = 1,
        subcontractorName = "TyneWear Ltd",
        totalPayments = "1,200.00",
        costOfMaterials = "500.00",
        totalDeducted = "240.00",
        amendment = "N"
      )

      when(mockBuilder.build(any[UserAnswers], any[Int])) thenReturn Some(payload)
      when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val ua = userAnswersWithCisId
        .set(MonthlyFinalValidationContinuationPage, NormalMode.toString)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmit(index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.SubcontractorDetailsAddedController.onPageLoadAfterFinalValidation(NormalMode).url

        val captor = ArgumentCaptor.forClass(classOf[UpdateMonthlyReturnItemRequest])
        verify(mockService).updateMonthlyReturnItem(captor.capture())(any[HeaderCarrier])
        captor.getValue mustBe payload
      }
    }

    "POST must redirect to SystemError when MonthlyReturnService fails with UpstreamErrorResponse" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val payload = UpdateMonthlyReturnItemRequest(
        instanceId = "i-123",
        taxYear = 2026,
        taxMonth = 3,
        subcontractorId = 1,
        subcontractorName = "TyneWear Ltd",
        totalPayments = "1,200.00",
        costOfMaterials = "500.00",
        totalDeducted = "240.00",
        amendment = "N"
      )

      when(mockBuilder.build(any[UserAnswers], any[Int])) thenReturn Some(payload)
      when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
        .thenReturn(Future.failed(UpstreamErrorResponse("boom", 500)))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmit(index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.SystemErrorController.onPageLoad().url
      }
    }

    "POST must redirect to SystemError when MonthlyReturnService throws a non-fatal exception" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val payload = UpdateMonthlyReturnItemRequest(
        instanceId = "i-123",
        taxYear = 2026,
        taxMonth = 3,
        subcontractorId = 1,
        subcontractorName = "TyneWear Ltd",
        totalPayments = "1,200.00",
        costOfMaterials = "500.00",
        totalDeducted = "240.00",
        amendment = "N"
      )

      when(mockBuilder.build(any[UserAnswers], any[Int])) thenReturn Some(payload)
      when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmit(index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.SystemErrorController.onPageLoad().url
      }
    }

    "GET with ID must return OK and the correct view" in {
      val ua = emptyUserAnswers
        .set(CisIdPage(subJourneyId), "i-123")
        .flatMap(_.set(SelectedSubcontractorForFlowPage(subJourneyId, index), subcontractor))
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(ua))
        .configure("features.multi-tab-enabled" -> true)
        .build()

      running(application) {
        val request = FakeRequest(GET, routes.CheckAnswersTotalPaymentsController.onPageLoadWithId(flowId, index).url)

        val result = route(application, request).value

        status(result) mustEqual OK

        val html = contentAsString(result)

        html must include("£1,200.00")
        html must include("£500.00")
        html must include("£240.00")

        html must include(s"/monthly-return/change-payment-details/$subJourneyId/$index")
        html must include(s"/monthly-return/change-materials-cost/$subJourneyId/$index")
      }
    }

    "GET with ID must redirect to JourneyRecovery when scoped subcontractor is missing" in {
      val ua = emptyUserAnswers
        .set(CisIdPage(subJourneyId), "i-123")
        .flatMap(_.set(SelectedSubcontractorPage(index), subcontractor))
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(ua))
        .configure("features.multi-tab-enabled" -> true)
        .build()

      running(application) {
        val request = FakeRequest(GET, routes.CheckAnswersTotalPaymentsController.onPageLoadWithId(flowId, index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "POST with ID must redirect to JourneyRecovery when payloadBuilder returns None" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val ua = emptyUserAnswers
        .set(CisIdPage(subJourneyId), "i-123")
        .success
        .value

      when(mockBuilder.build(any[UserAnswers], any[String], any[Int]))
        .thenReturn(None)

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmitWithId(flowId, index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockService, never).updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier])
      }
    }

    "POST with ID must call MonthlyReturnService and redirect to scoped SubcontractorDetailsAdded on success" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val payload = UpdateMonthlyReturnItemRequest(
        instanceId = "i-123",
        taxYear = 2026,
        taxMonth = 3,
        subcontractorId = 1,
        subcontractorName = "TyneWear Ltd",
        totalPayments = "1,200.00",
        costOfMaterials = "500.00",
        totalDeducted = "240.00",
        amendment = "N"
      )

      when(mockBuilder.build(any[UserAnswers], any[String], any[Int]))
        .thenReturn(Some(payload))

      when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val ua = emptyUserAnswers
        .set(CisIdPage(subJourneyId), "i-123")
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmitWithId(flowId, index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.SubcontractorDetailsAddedController.onPageLoadWithId(flowId, NormalMode).url

        val captor = ArgumentCaptor.forClass(classOf[UpdateMonthlyReturnItemRequest])
        verify(mockService).updateMonthlyReturnItem(captor.capture())(any[HeaderCarrier])
        captor.getValue mustBe payload
      }
    }

    "POST with ID must redirect to scoped SubcontractorDetailsAdded after Final Validation when continuation is valid" in {
      val mockService = mock[MonthlyReturnService]
      val mockBuilder = mock[MonthlyReturnItemPayloadBuilder]

      val payload = UpdateMonthlyReturnItemRequest(
        instanceId = "i-123",
        taxYear = 2026,
        taxMonth = 3,
        subcontractorId = 1,
        subcontractorName = "TyneWear Ltd",
        totalPayments = "1,200.00",
        costOfMaterials = "500.00",
        totalDeducted = "240.00",
        amendment = "N"
      )

      when(mockBuilder.build(any[UserAnswers], any[String], any[Int]))
        .thenReturn(Some(payload))

      when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
        .thenReturn(Future.successful(()))

      val ua = emptyUserAnswers
        .set(CisIdPage(subJourneyId), "i-123")
        .flatMap(_.set(MonthlyFinalValidationContinuationPage(subJourneyId), NormalMode.toString))
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder].toInstance(mockBuilder)
          )
          .build()

      running(application) {
        val request = FakeRequest(POST, routes.CheckAnswersTotalPaymentsController.onSubmitWithId(flowId, index).url)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.SubcontractorDetailsAddedController.onPageLoadAfterFinalValidationWithId(flowId, NormalMode).url

        val captor = ArgumentCaptor.forClass(classOf[UpdateMonthlyReturnItemRequest])
        verify(mockService).updateMonthlyReturnItem(captor.capture())(any[HeaderCarrier])
        captor.getValue mustBe payload
      }
    }

    Seq(true, false).foreach { finalValidationCompleted =>
      s"POST with ID must update only the scoped amended standard return when Final Validation completed is $finalValidationCompleted" in {
        val mockService = mock[MonthlyReturnService]
        val otherId     = UUID.randomUUID().toString
        val taxDate     = LocalDate.of(2026, 3, 1)

        when(mockService.updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier]))
          .thenReturn(Future.unit)

        val ua = emptyUserAnswers
          .setOrException(CisIdPage(subJourneyId), "i-123")
          .setOrException(DateConfirmPaymentsPage(subJourneyId), taxDate)
          .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
          .setOrException(SelectedSubcontractorForFlowPage(subJourneyId, index), subcontractor)
          .setOrException(CisIdPage(otherId), "other-cis-id")
          .setOrException(DateConfirmPaymentsPage(otherId), LocalDate.of(2026, 4, 1))
          .setOrException(ReturnTypePage(otherId), MonthlyStandardReturn)
          .setOrException(
            SelectedSubcontractorForFlowPage(otherId, index),
            subcontractor.copy(
              id = 999L,
              name = "Other Subcontractor",
              totalPaymentsMade = Some(BigDecimal("9000"))
            )
          )
          .setOrException(CisIdPage, "legacy-cis-id")
          .setOrException(DateConfirmPaymentsPage, LocalDate.of(2026, 5, 1))
          .setOrException(ReturnTypePage, MonthlyStandardReturn)
          .setOrException(
            SelectedSubcontractorPage(index),
            subcontractor.copy(
              id = 888L,
              name = "Legacy Subcontractor",
              totalPaymentsMade = Some(BigDecimal("8000"))
            )
          )
          .setOrException(MonthlyFinalValidationContinuationPage, NormalMode.toString)
          .setOrException(MonthlyFinalValidationContinuationPage(otherId), NormalMode.toString)

        val userAnswers =
          if (finalValidationCompleted) {
            ua.setOrException(
              MonthlyFinalValidationContinuationPage(subJourneyId),
              NormalMode.toString
            )
          } else {
            ua
          }

        val application =
          applicationBuilder(userAnswers = Some(userAnswers))
            .configure("features.multi-tab-enabled" -> true)
            .overrides(
              bind[MonthlyReturnService].toInstance(mockService),
              bind[MonthlyReturnItemPayloadBuilder]
                .toInstance(new MonthlyReturnItemPayloadBuilderImpl())
            )
            .build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.CheckAnswersTotalPaymentsController
              .onSubmitWithId(flowId, index)
              .url
          )

          val result = route(application, request).value

          val expectedRoute =
            if (finalValidationCompleted) {
              routes.SubcontractorDetailsAddedController
                .onPageLoadAfterFinalValidationWithId(flowId, NormalMode)
            } else {
              routes.SubcontractorDetailsAddedController
                .onPageLoadWithId(flowId, NormalMode)
            }

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual expectedRoute.url

          val captor = ArgumentCaptor.forClass(classOf[UpdateMonthlyReturnItemRequest])

          verify(mockService)
            .updateMonthlyReturnItem(captor.capture())(any[HeaderCarrier])

          captor.getValue mustBe UpdateMonthlyReturnItemRequest(
            instanceId = "i-123",
            taxYear = 2026,
            taxMonth = 3,
            subcontractorId = 1L,
            subcontractorName = "TyneWear Ltd",
            totalPayments = "1,200.00",
            costOfMaterials = "500.00",
            totalDeducted = "240.00",
            amendment = "Y"
          )
        }
      }
    }

    "POST with ID must redirect to JourneyRecovery when the scoped tax period is missing even if a legacy tax period exists" in {
      val mockService = mock[MonthlyReturnService]

      val ua = emptyUserAnswers
        .setOrException(CisIdPage(subJourneyId), "i-123")
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
        .setOrException(SelectedSubcontractorForFlowPage(subJourneyId, index), subcontractor)
        .setOrException(CisIdPage, "legacy-cis-id")
        .setOrException(DateConfirmPaymentsPage, LocalDate.of(2026, 5, 1))
        .setOrException(ReturnTypePage, MonthlyStandardReturn)
        .setOrException(SelectedSubcontractorPage(index), subcontractor)

      val application =
        applicationBuilder(userAnswers = Some(ua))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[MonthlyReturnItemPayloadBuilder]
              .toInstance(new MonthlyReturnItemPayloadBuilderImpl())
          )
          .build()

      running(application) {
        val request = FakeRequest(
          POST,
          routes.CheckAnswersTotalPaymentsController
            .onSubmitWithId(flowId, index)
            .url
        )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockService, never)
          .updateMonthlyReturnItem(any[UpdateMonthlyReturnItemRequest])(any[HeaderCarrier])
      }
    }
  }
}
