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
import models.NormalMode
import models.UserAnswers
import models.ReturnType
import models.finalvalidation.MonthlyFinalValidationSource
import models.monthlyreturns.*
import models.requests.*
import navigation.Navigator
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.finalvalidations.MonthlyFinalValidationSourcePage
import pages.monthlyreturns.*
import play.api.inject.bind
import play.api.mvc.AnyContentAsEmpty
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.*
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}

import java.util.UUID
import scala.concurrent.Future

class ContinueReturnJourneyControllerSpec extends SpecBase with MockitoSugar {

  private val continueReturnJourneyUrl =
    "/monthly-return/continue-return-journey?instanceId=CIS-123&taxYear=2025&taxMonth=1"

  "ContinueReturnJourneyController" - {

    "must save final user answers and redirect to next page when population succeeds" in {
      val mockService     = mock[MonthlyReturnService]
      val mockNavigator   = mock[Navigator]
      val mockSessionRepo = mock[SessionRepository]

      val updatedAnswers    = UserAnswers("id")
      val finalAnswers      = updatedAnswers.set(CisIdPage, "CIS-123").success.value
      val answersWithOrigin = finalAnswers.setOrException(pages.monthlyreturns.IsResumedMonthlyReturnPage, true)
      val nextPage          = controllers.routes.JourneyRecoveryController.onPageLoad()

      when(
        mockService.populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(Right(updatedAnswers)))

      when(
        mockService.populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(finalAnswers))

      when(mockSessionRepo.set(answersWithOrigin))
        .thenReturn(Future.successful(true))

      when(mockNavigator.nextPage(DateConfirmPaymentsPage, NormalMode, answersWithOrigin))
        .thenReturn(nextPage)

      val application = applicationBuilder()
        .overrides(
          bind[MonthlyReturnService].toInstance(mockService),
          bind[Navigator].toInstance(mockNavigator),
          bind[SessionRepository].toInstance(mockSessionRepo)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, continueReturnJourneyUrl).withBody(AnyContentAsEmpty)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe nextPage.url

        val requestCaptor = ArgumentCaptor.forClass(classOf[GetMonthlyReturnForEditRequest])

        verify(mockService).populateUserAnswersForContinueJourney(any[UserAnswers], requestCaptor.capture())(
          any[HeaderCarrier]
        )

        verify(mockService).populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])

        verify(mockSessionRepo).set(answersWithOrigin)
        verify(mockNavigator).nextPage(DateConfirmPaymentsPage, NormalMode, answersWithOrigin)

        requestCaptor.getValue mustBe GetMonthlyReturnForEditRequest(
          instanceId = "CIS-123",
          taxYear = 2025,
          taxMonth = 1,
          false
        )
      }
    }

    "must save Final Validation source when resuming a standard return with subcontractors" in {
      val mockService     = mock[MonthlyReturnService]
      val mockNavigator   = mock[Navigator]
      val mockSessionRepo = mock[SessionRepository]

      val updatedAnswers    = UserAnswers("id")
      val finalAnswers      = updatedAnswers
        .setOrException(CisIdPage, "CIS-123")
        .setOrException(ReturnTypePage, ReturnType.MonthlyStandardReturn)
        .setOrException(
          SelectedSubcontractorPage(1),
          SelectedSubcontractor(
            id = 123L,
            name = "TyneWear Ltd",
            totalPaymentsMade = Some(BigDecimal(100)),
            costOfMaterials = Some(BigDecimal(50)),
            totalTaxDeducted = Some(BigDecimal(10))
          )
        )
      val answersWithSource = finalAnswers.setOrException(
        MonthlyFinalValidationSourcePage,
        MonthlyFinalValidationSource.WhichSubcontractorsToAdd(NormalMode.toString)
      )
      val answersWithOrigin = answersWithSource.setOrException(pages.monthlyreturns.IsResumedMonthlyReturnPage, true)
      val nextPage          = controllers.routes.JourneyRecoveryController.onPageLoad()

      when(
        mockService.populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(Right(updatedAnswers)))

      when(
        mockService.populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(finalAnswers))

      when(mockSessionRepo.set(answersWithOrigin))
        .thenReturn(Future.successful(true))

      when(mockNavigator.nextPage(DateConfirmPaymentsPage, NormalMode, answersWithOrigin))
        .thenReturn(nextPage)

      val application = applicationBuilder()
        .overrides(
          bind[MonthlyReturnService].toInstance(mockService),
          bind[Navigator].toInstance(mockNavigator),
          bind[SessionRepository].toInstance(mockSessionRepo)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, continueReturnJourneyUrl).withBody(AnyContentAsEmpty)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe nextPage.url

        verify(mockSessionRepo).set(answersWithOrigin)
        verify(mockNavigator).nextPage(DateConfirmPaymentsPage, NormalMode, answersWithOrigin)
      }
    }

    "must redirect to JourneyRecovery when initial population fails" in {
      val mockService     = mock[MonthlyReturnService]
      val mockNavigator   = mock[Navigator]
      val mockSessionRepo = mock[SessionRepository]

      when(
        mockService.populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(Left("boom")))

      val application = applicationBuilder()
        .overrides(
          bind[MonthlyReturnService].toInstance(mockService),
          bind[Navigator].toInstance(mockNavigator),
          bind[SessionRepository].toInstance(mockSessionRepo)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, continueReturnJourneyUrl).withBody(AnyContentAsEmpty)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url

        val requestCaptor = ArgumentCaptor.forClass(classOf[GetMonthlyReturnForEditRequest])

        verify(mockService).populateUserAnswersForContinueJourney(any[UserAnswers], requestCaptor.capture())(
          any[HeaderCarrier]
        )

        verify(mockService, never()).populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])

        verifyNoInteractions(mockNavigator)
        verifyNoInteractions(mockSessionRepo)

        requestCaptor.getValue mustBe GetMonthlyReturnForEditRequest(
          instanceId = "CIS-123",
          taxYear = 2025,
          taxMonth = 1,
          isAmendment = false
        )
      }
    }

    "must redirect to JourneyRecovery when agent client data population fails" in {
      val mockService     = mock[MonthlyReturnService]
      val mockNavigator   = mock[Navigator]
      val mockSessionRepo = mock[SessionRepository]

      val updatedAnswers = UserAnswers("id")

      when(
        mockService.populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(Right(updatedAnswers)))

      when(
        mockService.populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])
      ).thenReturn(Future.failed(new RuntimeException("boom")))

      val application = applicationBuilder()
        .overrides(
          bind[MonthlyReturnService].toInstance(mockService),
          bind[Navigator].toInstance(mockNavigator),
          bind[SessionRepository].toInstance(mockSessionRepo)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, continueReturnJourneyUrl).withBody(AnyContentAsEmpty)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockService)
          .populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
            any[HeaderCarrier]
          )

        verify(mockService).populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])

        verifyNoInteractions(mockNavigator)
        verifyNoInteractions(mockSessionRepo)
      }
    }

    "must redirect to UnauthorisedOrganisationAffinity when reconcile returns PRECONDITION_FAILED" in {
      val mockService     = mock[MonthlyReturnService]
      val mockNavigator   = mock[Navigator]
      val mockSessionRepo = mock[SessionRepository]
      val mockReconcile   = mock[FormpRdsReconcileService]

      val updatedAnswers = UserAnswers("id")

      when(
        mockService.populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(Right(updatedAnswers)))

      when(
        mockService.populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(updatedAnswers))

      when(mockSessionRepo.set(any())).thenReturn(Future.successful(true))

      when(mockReconcile.reconcile(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(UpstreamErrorResponse("missing", PRECONDITION_FAILED, PRECONDITION_FAILED)))

      val application = applicationBuilder(formpRdsReconcileService = mockReconcile)
        .overrides(
          bind[MonthlyReturnService].toInstance(mockService),
          bind[Navigator].toInstance(mockNavigator),
          bind[SessionRepository].toInstance(mockSessionRepo)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, continueReturnJourneyUrl).withBody(AnyContentAsEmpty)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe
          controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad().url

        verify(mockReconcile).reconcile(eqTo("CIS-123"), any(), any())(any[HeaderCarrier])
      }
    }

    "must redirect to JourneyRecovery when reconcile returns a general error" in {
      val mockService     = mock[MonthlyReturnService]
      val mockNavigator   = mock[Navigator]
      val mockSessionRepo = mock[SessionRepository]
      val mockReconcile   = mock[FormpRdsReconcileService]

      val updatedAnswers = UserAnswers("id")

      when(
        mockService.populateUserAnswersForContinueJourney(any[UserAnswers], any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(Right(updatedAnswers)))

      when(
        mockService.populateAgentClientDataIfRequired(
          ua = any[UserAnswers],
          userId = any[String],
          isAgent = any[Boolean]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(updatedAnswers))

      when(mockSessionRepo.set(any())).thenReturn(Future.successful(true))

      when(mockReconcile.reconcile(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.failed(new RuntimeException("boom")))

      val application = applicationBuilder(formpRdsReconcileService = mockReconcile)
        .overrides(
          bind[MonthlyReturnService].toInstance(mockService),
          bind[Navigator].toInstance(mockNavigator),
          bind[SessionRepository].toInstance(mockSessionRepo)
        )
        .build()

      running(application) {
        val request = FakeRequest(GET, continueReturnJourneyUrl).withBody(AnyContentAsEmpty)

        val result = route(application, request).value

        status(result) mustBe SEE_OTHER
        redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockReconcile).reconcile(eqTo("CIS-123"), any(), any())(any[HeaderCarrier])
      }
    }

    // Multi-tab
    "continueReturnJourneyWithCisId" - {

      "must preserve existing answers and redirect to the next scoped page" in {
        val mockService     = mock[MonthlyReturnService]
        val mockSessionRepo = mock[SessionRepository]
        val mockTaxpayerSvc = mock[CisTaxpayerService]
        val mockReconcile   = mock[FormpRdsReconcileService]
        val mockNavigator   = mock[Navigator]
        val taxpayer        = mock[CisTaxpayer]
        val otherId         = UUID.randomUUID().toString

        val existingAnswers = UserAnswers("id").setOrException(CisIdPage(otherId), "OTHER-CIS")
        val nextPage        = controllers.routes.JourneyRecoveryController.onPageLoad()

        when(taxpayer.uniqueId).thenReturn("CIS-123")
        when(taxpayer.taxOfficeNumber).thenReturn("123")
        when(taxpayer.taxOfficeRef).thenReturn("AB456")

        when(mockTaxpayerSvc.findForOrganisation(using any[IdentifierRequest[?]]))
          .thenReturn(Future.successful(taxpayer))

        when(mockSessionRepo.get(any[String]))
          .thenReturn(Future.successful(Some(existingAnswers)))

        when(mockSessionRepo.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        when(mockReconcile.reconcile(any(), any(), any())(any[HeaderCarrier]))
          .thenReturn(Future.unit)

        when(
          mockService.populateUserAnswersForContinueJourney(
            any[UserAnswers],
            any[String],
            any[GetMonthlyReturnForEditRequest]
          )(any[HeaderCarrier])
        ).thenReturn(Future.successful(Right(existingAnswers)))

        when(
          mockNavigator.nextPage(
            any[UUID],
            any[DateConfirmPaymentsPage],
            eqTo(NormalMode),
            any[UserAnswers]
          )
        ).thenReturn(nextPage)

        val application = applicationBuilder(isAgent = false, formpRdsReconcileService = mockReconcile)
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[MonthlyReturnService].toInstance(mockService),
            bind[SessionRepository].toInstance(mockSessionRepo),
            bind[CisTaxpayerService].toInstance(mockTaxpayerSvc),
            bind[Navigator].toInstance(mockNavigator)
          )
          .build()

        running(application) {
          val request = FakeRequest(
            GET,
            routes.ContinueReturnJourneyController
              .continueReturnJourneyWithCisId(
                ContinueReturnJourneyQueryParams("CIS-123", 2025, 1)
              )
              .url
          ).withBody(AnyContentAsEmpty)

          val result = route(application, request).value

          status(result) mustBe SEE_OTHER

          val idCaptor      = ArgumentCaptor.forClass(classOf[String])
          val requestCaptor = ArgumentCaptor.forClass(classOf[GetMonthlyReturnForEditRequest])
          val answersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockService).populateUserAnswersForContinueJourney(
            eqTo(existingAnswers),
            idCaptor.capture(),
            requestCaptor.capture()
          )(any[HeaderCarrier])

          verify(mockSessionRepo).set(answersCaptor.capture())

          val id     = idCaptor.getValue
          val flowId = UUID.fromString(id)
          val saved  = answersCaptor.getValue

          redirectLocation(result).value mustBe nextPage.url

          verify(mockNavigator).nextPage(
            flowId,
            DateConfirmPaymentsPage(id),
            NormalMode,
            saved
          )

          saved.get(CisIdPage(otherId)) mustBe Some("OTHER-CIS")
          saved.get(IsResumedMonthlyReturnPage(id)) mustBe Some(true)

          requestCaptor.getValue mustBe GetMonthlyReturnForEditRequest(
            instanceId = "CIS-123",
            taxYear = 2025,
            taxMonth = 1,
            isAmendment = false
          )
        }
      }
    }
  }
}
