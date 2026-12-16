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
import forms.monthlyreturns.PaymentDetailsConfirmationFormProvider
import models.*
import models.ReturnType.{MonthlyAmendedStandardReturn, MonthlyStandardReturn}
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.monthlyreturns.*
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.monthlyreturns.PaymentDetailsConfirmationView

import java.time.LocalDate
import java.util.UUID
import scala.concurrent.Future

class PaymentDetailsConfirmationControllerSpec extends SpecBase with MockitoSugar {

  private val flowId       = UUID.fromString("123e4567-e89b-12d3-a456-426614174000")
  private val subJourneyId = flowId.toString

  private val userAnswersWithId: UserAnswers = userAnswersWithCisId
    .setOrException(CisIdPage(subJourneyId), "i-123")
    .setOrException(ReturnTypePage(subJourneyId), MonthlyStandardReturn)

  def onwardRoute = Call("GET", "/foo")

  val formProvider = new PaymentDetailsConfirmationFormProvider()
  val form         = formProvider()

  lazy val paymentDetailsConfirmationRoute       = routes.PaymentDetailsConfirmationController.onPageLoad(NormalMode).url
  lazy val paymentDetailsConfirmationRouteWithId =
    routes.PaymentDetailsConfirmationController.onPageLoadWithId(flowId, NormalMode).url

  "PaymentDetailsConfirmation Controller" - {

    "must return OK and the correct view for a GET" in {
      val userAnswers = userAnswersWithCisId
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode, true)(request, messages(application)).toString
      }
    }

    "must return OK and the amendment view for a GET when return type is amended" in {
      val userAnswers = userAnswersWithCisId
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(form, NormalMode, true)(request, messages(application)).toString
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {

      val userAnswers = userAnswersWithCisId
        .set(PaymentDetailsConfirmationPage, true)
        .success
        .value
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRoute)

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(true), NormalMode, true)(
          request,
          messages(application)
        ).toString
      }
    }

    "must redirect to the next page when valid data is submitted" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, paymentDetailsConfirmationRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {
      val userAnswers = userAnswersWithCisId
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request =
          FakeRequest(POST, paymentDetailsConfirmationRoute)
            .withFormUrlEncodedBody(("value", ""))

        val boundForm = form.bind(Map("value" -> ""))

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode, true)(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, paymentDetailsConfirmationRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to confirm cancel amendment page when cancelling amendment" in {
      val application = applicationBuilder(userAnswers = Some(userAnswersWithCisId)).build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.PaymentDetailsConfirmationController.onCancelAmendment().url
          )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.amend.routes.ConfirmCancelAmendmentYesNoController.onPageLoad().url
      }
    }

    "must return OK and the non-amendment view for a GET when return type is not amended" in {
      val userAnswers = userAnswersWithCisId
        .set(ReturnTypePage, MonthlyStandardReturn)
        .success
        .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(form, NormalMode, false)(request, messages(application)).toString
      }
    }

    "must throw when ReturnTypePage is missing on GET" in {
      val application = applicationBuilder(userAnswers = Some(userAnswersWithCisId)).build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRoute)

        val result = route(application, request).value

        whenReady(result.failed) { ex =>
          ex mustBe a[RuntimeException]
          ex.getMessage mustBe "ReturnTypePage not found in user answers"
        }
      }
    }

    "must return OK and the amendment view for a GET with ID when the question has previously been answered" in {

      val userAnswers = userAnswersWithId
        .setOrException(ReturnTypePage, MonthlyStandardReturn)
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
        .setOrException(PaymentDetailsConfirmationPage, false)
        .setOrException(PaymentDetailsConfirmationPage(subJourneyId), true)

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .configure("features.multi-tab-enabled" -> true)
        .build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRouteWithId)

        val result = route(application, request).value

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        val formAction = Some(
          routes.PaymentDetailsConfirmationController.onSubmitWithId(flowId, NormalMode)
        )

        val cancelAction = Some(routes.PaymentDetailsConfirmationController.onCancelAmendmentWithId(flowId))

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(form.fill(true), NormalMode, true, formAction, cancelAction)(
            request,
            messages(application)
          ).toString
      }
    }

    "must return OK and the non-amendment view for a GET with ID when return type is not amended" in {

      val userAnswers = userAnswersWithId
        .setOrException(ReturnTypePage, MonthlyAmendedStandardReturn)

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .configure("features.multi-tab-enabled" -> true)
        .build()

      running(application) {
        val request = FakeRequest(GET, paymentDetailsConfirmationRouteWithId)

        val result = route(application, request).value

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        val formAction = Some(
          routes.PaymentDetailsConfirmationController.onSubmitWithId(flowId, NormalMode)
        )

        val cancelAction = None

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(form, NormalMode, false, formAction, cancelAction)(
            request,
            messages(application)
          ).toString
      }
    }

    "must redirect to scoped Employment Status Declaration when true is submitted with ID" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val userAnswers = userAnswersWithId
        .setOrException(PaymentDetailsConfirmationPage, false)

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(
            POST,
            routes.PaymentDetailsConfirmationController.onSubmitWithId(flowId, NormalMode).url
          )
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.EmploymentStatusDeclarationController.onPageLoadWithId(flowId, NormalMode).url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        captor.getValue.get(PaymentDetailsConfirmationPage(subJourneyId)) mustBe Some(true)
        captor.getValue.get(PaymentDetailsConfirmationPage) mustBe Some(false)
      }
    }

    "must redirect to scoped Subcontractor Details Added when false is submitted with ID" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val userAnswers = userAnswersWithId
        .setOrException(PaymentDetailsConfirmationPage, true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request =
          FakeRequest(
            POST,
            routes.PaymentDetailsConfirmationController.onSubmitWithId(flowId, NormalMode).url
          )
            .withFormUrlEncodedBody(("value", "false"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          routes.SubcontractorDetailsAddedController.onPageLoadWithId(flowId, NormalMode).url

        val captor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(captor.capture())

        captor.getValue.get(PaymentDetailsConfirmationPage(subJourneyId)) mustBe Some(false)
        captor.getValue.get(PaymentDetailsConfirmationPage) mustBe Some(true)
      }
    }

    "must return a Bad Request and errors when invalid data is submitted with ID" in {

      val userAnswers = userAnswersWithId
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .configure("features.multi-tab-enabled" -> true)
        .build()

      running(application) {
        val request =
          FakeRequest(
            POST,
            routes.PaymentDetailsConfirmationController.onSubmitWithId(flowId, NormalMode).url
          )
            .withFormUrlEncodedBody(("value", ""))

        val boundForm = form.bind(Map("value" -> ""))

        val view = application.injector.instanceOf[PaymentDetailsConfirmationView]

        val formAction = Some(
          routes.PaymentDetailsConfirmationController.onSubmitWithId(flowId, NormalMode)
        )

        val cancelAction = None

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual
          view(boundForm, NormalMode, true, formAction, cancelAction)(
            request,
            messages(application)
          ).toString
      }
    }

    "must redirect to scoped ConfirmCancelAmendmentYesNo when cancelling amendment with ID" in {

      val userAnswers = userAnswersWithId
        .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)

      val application = applicationBuilder(userAnswers = Some(userAnswers))
        .configure("features.multi-tab-enabled" -> true)
        .build()

      running(application) {
        val request =
          FakeRequest(
            GET,
            routes.PaymentDetailsConfirmationController.onCancelAmendmentWithId(flowId).url
          )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.amend.routes.ConfirmCancelAmendmentYesNoController.onPageLoadWithId(flowId).url
      }
    }

    for {
      mode  <- Seq(NormalMode, CheckMode)
      value <- Seq(true, false)
    }
      s"must redirect correctly when $value is submitted for a scoped amended standard return in $mode" in {
        val mockSessionRepository = mock[SessionRepository]

        when(mockSessionRepository.set(any[UserAnswers]))
          .thenReturn(Future.successful(true))

        val otherId = UUID.randomUUID().toString
        val taxDate = LocalDate.of(2025, 10, 1)

        val userAnswers = userAnswersWithId
          .setOrException(ReturnTypePage(subJourneyId), MonthlyAmendedStandardReturn)
          .setOrException(DateConfirmPaymentsPage(subJourneyId), taxDate)
          .setOrException(PaymentDetailsConfirmationPage(subJourneyId), !value)
          .setOrException(PaymentDetailsConfirmationPage(otherId), !value)
          .setOrException(PaymentDetailsConfirmationPage, !value)
          .setOrException(ReturnTypePage, MonthlyStandardReturn)

        val application =
          applicationBuilder(userAnswers = Some(userAnswers))
            .configure("features.multi-tab-enabled" -> true)
            .overrides(
              bind[SessionRepository].toInstance(mockSessionRepository)
            )
            .build()

        running(application) {
          val request = FakeRequest(
            POST,
            routes.PaymentDetailsConfirmationController
              .onSubmitWithId(flowId, mode)
              .url
          ).withFormUrlEncodedBody("value" -> value.toString)

          val result = route(application, request).value

          val expectedRoute = (mode, value) match {
            case (NormalMode, true) =>
              routes.EmploymentStatusDeclarationController
                .onPageLoadWithId(flowId, NormalMode)

            case (NormalMode, false) =>
              routes.SubcontractorDetailsAddedController
                .onPageLoadWithId(flowId, NormalMode)

            case (CheckMode, _) =>
              routes.CheckYourAnswersController.onPageLoadWithId(flowId)
          }

          status(result) mustEqual SEE_OTHER
          redirectLocation(result).value mustEqual expectedRoute.url

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(mockSessionRepository).set(captor.capture())

          val savedAnswers = captor.getValue

          savedAnswers.get(PaymentDetailsConfirmationPage(subJourneyId)) mustBe Some(value)
          savedAnswers.get(PaymentDetailsConfirmationPage(otherId)) mustBe Some(!value)
          savedAnswers.get(PaymentDetailsConfirmationPage) mustBe Some(!value)
          savedAnswers.get(ReturnTypePage(subJourneyId)) mustBe Some(MonthlyAmendedStandardReturn)
          savedAnswers.get(ReturnTypePage) mustBe Some(MonthlyStandardReturn)
          savedAnswers.get(DateConfirmPaymentsPage(subJourneyId)) mustBe Some(taxDate)
        }
      }
  }
}
