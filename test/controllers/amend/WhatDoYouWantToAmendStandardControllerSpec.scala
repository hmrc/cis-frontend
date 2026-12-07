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

package controllers.amend

import base.SpecBase
import forms.amend.WhatDoYouWantToAmendStandardFormProvider
import models.{NormalMode, UserAnswers}
import models.amend.WhatDoYouWantToAmendStandard
import models.finalvalidation.MonthlyFinalValidationSource
import models.monthlyreturns.{GetAllMonthlyReturnDetailsResponse, MonthlyReturn, MonthlyReturnItem, Subcontractor}
import models.ReturnType.MonthlyAmendedStandardReturn
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.amend.*
import pages.finalvalidations.*
import pages.monthlyreturns.*
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.{AmendMonthlyReturnService, MonthlyReturnService}
import views.html.amend.WhatDoYouWantToAmendStandardView

import java.time.LocalDate
import java.util.UUID
import scala.concurrent.Future

class WhatDoYouWantToAmendStandardControllerSpec extends SpecBase with MockitoSugar {

  lazy val whatDoYouWantToAmendStandardRoute = routes.WhatDoYouWantToAmendStandardController.onPageLoad().url

  val formProvider = new WhatDoYouWantToAmendStandardFormProvider()
  val form         = formProvider()

  val cisId   = "12345678"
  val taxDate = LocalDate.of(2023, 1, 5)

  val flowId = UUID.randomUUID()
  val id     = flowId.toString

  val baseAnswers = emptyUserAnswers
    .set(CisIdPage, cisId)
    .success
    .value
    .set(DateConfirmPaymentsPage, taxDate)
    .success
    .value

  val scopedBaseAnswers = emptyUserAnswers
    .setOrException(CisIdPage(id), cisId)
    .setOrException(DateConfirmPaymentsPage(id), taxDate)
    .setOrException(ReturnTypePage(id), MonthlyAmendedStandardReturn)

  val mockMonthlyReturn = GetAllMonthlyReturnDetailsResponse(
    scheme = Nil,
    monthlyReturn = Seq(MonthlyReturn(1L, 2023, 1)),
    subcontractors = Seq(
      Subcontractor(
        1L,
        Some("utr"),
        None,
        None,
        None,
        Some("First"),
        None,
        None,
        Some("Last"),
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        Some(100L),
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        None,
        Some("First Last")
      )
    ),
    monthlyReturnItems = Seq(
      MonthlyReturnItem(
        1L,
        1L,
        Some("100.00"),
        Some("20.00"),
        Some("10.00"),
        None,
        Some(1L),
        Some("First Last"),
        None,
        Some(100L)
      )
    ),
    submission = Nil
  )

  "WhatDoYouWantToAmendStandard Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, whatDoYouWantToAmendStandardRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[WhatDoYouWantToAmendStandardView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form)(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {

      val userAnswers = UserAnswers(userAnswersId)
        .set(WhatDoYouWantToAmendStandardPage, WhatDoYouWantToAmendStandard.values.head)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, whatDoYouWantToAmendStandardRoute)

        val view = application.injector.instanceOf[WhatDoYouWantToAmendStandardView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(WhatDoYouWantToAmendStandard.values.head))(
          request,
          messages(application)
        ).toString
      }
    }

    "must redirect to Are You Sure You Want To Amend when 'Amend to Nil Return' is submitted" in {

      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn Future.successful(
        mockMonthlyReturn
      )

      val application =
        applicationBuilder(userAnswers = Some(baseAnswers))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendToNilReturn.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.AreYouSureYouWantToAmendYesNoController.onPageLoad().url

        verify(mockMonthlyReturnService).retrieveMonthlyReturnForEditDetails(any())(any())
        verify(mockSessionRepository).set(any())
      }
    }

    "must redirect to Subcontractor Details Added when 'Amend Payment or Subcontractor Details' is submitted" in {

      val mockSessionRepository         = mock[SessionRepository]
      val mockMonthlyReturnService      = mock[MonthlyReturnService]
      val mockAmendMonthlyReturnService = mock[AmendMonthlyReturnService]

      val answersWithFinalValidationState = baseAnswers
        .setOrException(FinalValidationDraftIdPage, "previous-draft")
        .setOrException(MonthlyFinalValidationContinuationPage, "CheckMode")
        .setOrException(
          MonthlyFinalValidationSourcePage,
          MonthlyFinalValidationSource.SelectSubcontractors
        )

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn Future.successful(
        mockMonthlyReturn
      )

      when(
        mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())
      ) thenReturn Future.successful(mockMonthlyReturn)

      when(
        mockAmendMonthlyReturnService.startStandardAmendment(any[UserAnswers]())(any())
      ) thenReturn Future.successful(Right(()))

      val application =
        applicationBuilder(userAnswers = Some(answersWithFinalValidationState))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
          .onPageLoad(models.NormalMode)
          .url

        verify(mockMonthlyReturnService).retrieveMonthlyReturnForEditDetails(any())(any())

        val userAnswersCaptor = org.mockito.ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository, times(2)).set(userAnswersCaptor.capture())

        val savedAnswers = userAnswersCaptor.getAllValues.get(1)
        savedAnswers.get(FinalValidationDraftIdPage) mustEqual None
        savedAnswers.get(MonthlyFinalValidationContinuationPage) mustEqual None
        savedAnswers.get(MonthlyFinalValidationSourcePage) mustEqual Some(
          MonthlyFinalValidationSource.WhichSubcontractorsToAdd(NormalMode.toString)
        )
      }
    }

    "must preselect an existing item using its own subcontractorId when its resource reference matches no subcontractor" in {

      val mockSessionRepository         = mock[SessionRepository]
      val mockMonthlyReturnService      = mock[MonthlyReturnService]
      val mockAmendMonthlyReturnService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn
        Future.successful(
          mockMonthlyReturn.copy(
            monthlyReturnItems = mockMonthlyReturn.monthlyReturnItems.map(_.copy(itemResourceReference = Some(999L)))
          )
        )
      when(mockAmendMonthlyReturnService.startStandardAmendment(any[UserAnswers]())(any())) thenReturn
        Future.successful(Right(()))

      val application =
        applicationBuilder(userAnswers = Some(baseAnswers))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
          .onPageLoad(NormalMode)
          .url

        val userAnswersCaptor = org.mockito.ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository, times(2)).set(userAnswersCaptor.capture())

        val selected = userAnswersCaptor.getAllValues.get(0).get(SelectedSubcontractorPage.all).value
        selected.values.map(_.id).toSeq mustEqual Seq(1L)
        selected.values.head.totalPaymentsMade mustEqual Some(BigDecimal("100.00"))
      }
    }

    "must not match a subcontractor without a resource reference to an item without one" in {

      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn
        Future.successful(
          mockMonthlyReturn.copy(
            subcontractors = mockMonthlyReturn.subcontractors.map(_.copy(subbieResourceRef = None)),
            monthlyReturnItems = mockMonthlyReturn.monthlyReturnItems
              .map(_.copy(itemResourceReference = None, subcontractorId = None))
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(baseAnswers))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.amend.routes.WhichSubcontractorsToAddController
          .onPageLoad(NormalMode)
          .url

        val userAnswersCaptor = org.mockito.ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(userAnswersCaptor.capture())

        userAnswersCaptor.getValue.get(SelectedSubcontractorPage.all).value mustBe empty
      }
    }

    "must not preselect an existing item whose subcontractor no longer exists" in {

      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn
        Future.successful(mockMonthlyReturn.copy(subcontractors = Nil))

      val application =
        applicationBuilder(userAnswers = Some(baseAnswers))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.amend.routes.WhichSubcontractorsToAddController
          .onPageLoad(NormalMode)
          .url

        val userAnswersCaptor = org.mockito.ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(userAnswersCaptor.capture())

        userAnswersCaptor.getValue.get(SelectedSubcontractorPage.all).value mustBe empty
      }
    }

    "must redirect to WhichSubcontractorsToAdd when 'Amend Payment or Subcontractor Details' is submitted with no subcontractors" in {

      val mockSessionRepository    = mock[SessionRepository]
      val mockMonthlyReturnService = mock[MonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn
        Future.successful(mockMonthlyReturn.copy(subcontractors = Nil, monthlyReturnItems = Nil))

      val application =
        applicationBuilder(userAnswers = Some(baseAnswers))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.amend.routes.WhichSubcontractorsToAddController
          .onPageLoad(NormalMode)
          .url

        verify(mockMonthlyReturnService).retrieveMonthlyReturnForEditDetails(any())(any())
        verify(mockSessionRepository, times(1)).set(any())
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers)).build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", "invalid value"))

        val boundForm = form.bind(Map("value" -> "invalid value"))

        val view = application.injector.instanceOf[WhatDoYouWantToAmendStandardView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm)(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, whatDoYouWantToAmendStandardRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.values.head.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if service failed" in {

      val mockSessionRepository         = mock[SessionRepository]
      val mockMonthlyReturnService      = mock[MonthlyReturnService]
      val mockAmendMonthlyReturnService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)
      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn Future.successful(
        mockMonthlyReturn
      )

      when(
        mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())
      ) thenReturn Future.successful(mockMonthlyReturn)

      when(
        mockAmendMonthlyReturnService.startStandardAmendment(any[UserAnswers]())(any())
      ) thenReturn Future.successful(Left("Missing amendment details"))

      val application =
        applicationBuilder(userAnswers = Some(baseAnswers))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, whatDoYouWantToAmendStandardRoute)
            .withFormUrlEncodedBody(("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url

        verify(mockMonthlyReturnService).retrieveMonthlyReturnForEditDetails(any())(any())
      }
    }

    // Multi-tab
    "must populate the view correctly on a multi-tab GET when the question has previously been answered" in {

      val answer = WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails

      val userAnswers = scopedBaseAnswers
        .setOrException(WhatDoYouWantToAmendStandardPage(id), answer)

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .build()

      running(application) {
        val request = FakeRequest(GET, routes.WhatDoYouWantToAmendStandardController.onPageLoadWithId(flowId).url)

        val view = application.injector.instanceOf[WhatDoYouWantToAmendStandardView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(
          form.fill(answer),
          Some(routes.WhatDoYouWantToAmendStandardController.onSubmitWithId(flowId))
        )(request, messages(application)).toString
      }
    }

    "must save scoped subcontractors and start a standard amendment on a multi-tab POST" in {

      val mockSessionRepository         = mock[SessionRepository]
      val mockMonthlyReturnService      = mock[MonthlyReturnService]
      val mockAmendMonthlyReturnService = mock[AmendMonthlyReturnService]

      val otherId = UUID.randomUUID().toString

      val userAnswers = scopedBaseAnswers
        .setOrException(FinalValidationDraftIdPage(id), "current-draft")
        .setOrException(FinalValidationDraftIdPage(otherId), "other-draft")
        .setOrException(FinalValidationDraftIdPage, "legacy-draft")
        .setOrException(MonthlyFinalValidationContinuationPage(id), NormalMode.toString)
        .setOrException(MonthlyFinalValidationContinuationPage(otherId), NormalMode.toString)
        .setOrException(MonthlyFinalValidationContinuationPage, NormalMode.toString)
        .setOrException(
          MonthlyFinalValidationSourcePage(otherId),
          MonthlyFinalValidationSource.SelectSubcontractors
        )
        .setOrException(
          MonthlyFinalValidationSourcePage,
          MonthlyFinalValidationSource.SelectSubcontractors
        )

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any())) thenReturn
        Future.successful(mockMonthlyReturn)

      when(
        mockAmendMonthlyReturnService.startStandardAmendment(any[UserAnswers](), any[String]())(any())
      ) thenReturn Future.successful(Right(()))

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyReturnService)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routes.WhatDoYouWantToAmendStandardController.onSubmitWithId(flowId).url)
            .withFormUrlEncodedBody(
              ("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString)
            )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadWithId(flowId, NormalMode)
            .url

        verify(mockAmendMonthlyReturnService)
          .startStandardAmendment(any[UserAnswers](), any[String]())(any())

        val userAnswersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(mockSessionRepository, times(2)).set(userAnswersCaptor.capture())

        val savedAnswers = userAnswersCaptor.getAllValues.get(1)

        savedAnswers.get(SelectedSubcontractorPage.all(id)).value.values.map(_.id).toSeq mustEqual Seq(1L)
        savedAnswers.get(WhichSubcontractorsToAddPage(id)) mustBe Some(Set("1"))
        savedAnswers.get(SelectedSubcontractorPage.all) mustBe None

        savedAnswers.get(FinalValidationDraftIdPage(id)) mustBe None
        savedAnswers.get(MonthlyFinalValidationContinuationPage(id)) mustBe None
        savedAnswers.get(MonthlyFinalValidationSourcePage(id)) mustBe Some(
          MonthlyFinalValidationSource.WhichSubcontractorsToAdd(NormalMode.toString)
        )

        savedAnswers.get(FinalValidationDraftIdPage(otherId)) mustBe Some("other-draft")
        savedAnswers.get(MonthlyFinalValidationContinuationPage(otherId)) mustBe Some(NormalMode.toString)
        savedAnswers.get(MonthlyFinalValidationSourcePage(otherId)) mustBe Some(
          MonthlyFinalValidationSource.SelectSubcontractors
        )

        savedAnswers.get(FinalValidationDraftIdPage) mustBe Some("legacy-draft")
        savedAnswers.get(MonthlyFinalValidationContinuationPage) mustBe Some(NormalMode.toString)
        savedAnswers.get(MonthlyFinalValidationSourcePage) mustBe Some(
          MonthlyFinalValidationSource.SelectSubcontractors
        )

        savedAnswers.get(DateConfirmPaymentsPage(id)) mustBe Some(taxDate)
      }
    }

    "must redirect to scoped AreYouSureYouWantToAmendYesNo when amending to a nil return" in {

      val mockSessionRepository         = mock[SessionRepository]
      val mockMonthlyReturnService      = mock[MonthlyReturnService]
      val mockAmendMonthlyReturnService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any()))
        .thenReturn(Future.successful(mockMonthlyReturn))

      val application =
        applicationBuilder(userAnswers = Some(scopedBaseAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyReturnService)
          )
          .build()

      running(application) {
        val request = FakeRequest(
          POST,
          routes.WhatDoYouWantToAmendStandardController.onSubmitWithId(flowId).url
        ).withFormUrlEncodedBody(
          ("value", WhatDoYouWantToAmendStandard.AmendToNilReturn.toString)
        )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.amend.routes.AreYouSureYouWantToAmendYesNoController.onPageLoadWithId(flowId).url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(mockSessionRepository).set(captor.capture())

        captor.getValue.get(WhatDoYouWantToAmendStandardPage(id)) mustBe Some(
          WhatDoYouWantToAmendStandard.AmendToNilReturn
        )

        captor.getValue.get(DateConfirmPaymentsPage(id)) mustBe Some(taxDate)

        verifyNoInteractions(mockAmendMonthlyReturnService)
      }
    }

    "must redirect to scoped WhichSubcontractorsToAdd when no subcontractors are preselected" in {

      val mockSessionRepository         = mock[SessionRepository]
      val mockMonthlyReturnService      = mock[MonthlyReturnService]
      val mockAmendMonthlyReturnService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any[UserAnswers]))
        .thenReturn(Future.successful(true))

      when(mockMonthlyReturnService.retrieveMonthlyReturnForEditDetails(any())(any()))
        .thenReturn(
          Future.successful(
            mockMonthlyReturn.copy(monthlyReturnItems = Nil)
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(scopedBaseAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(mockMonthlyReturnService),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyReturnService)
          )
          .build()

      running(application) {
        val request = FakeRequest(
          POST,
          routes.WhatDoYouWantToAmendStandardController.onSubmitWithId(flowId).url
        ).withFormUrlEncodedBody(
          ("value", WhatDoYouWantToAmendStandard.AmendPaymentOrSubcontractorDetails.toString)
        )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.amend.routes.WhichSubcontractorsToAddController
            .onPageLoadWithId(flowId, NormalMode)
            .url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(mockSessionRepository).set(captor.capture())

        captor.getValue.get(SelectedSubcontractorPage.all(id)) mustBe
          Some(Map.empty[Int, models.monthlyreturns.SelectedSubcontractor])

        captor.getValue.get(DateConfirmPaymentsPage(id)) mustBe Some(taxDate)

        verifyNoInteractions(mockAmendMonthlyReturnService)
      }
    }

    "must return a Bad Request and preserve the multi-tab form action when invalid data is submitted" in {

      val application =
        applicationBuilder(userAnswers = Some(scopedBaseAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .build()

      running(application) {
        val request =
          FakeRequest(POST, routes.WhatDoYouWantToAmendStandardController.onSubmitWithId(flowId).url)
            .withFormUrlEncodedBody(("value", "invalid value"))

        val boundForm = form.bind(Map("value" -> "invalid value"))

        val view = application.injector.instanceOf[WhatDoYouWantToAmendStandardView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(
          boundForm,
          Some(routes.WhatDoYouWantToAmendStandardController.onSubmitWithId(flowId))
        )(request, messages(application)).toString
      }
    }
  }
}
