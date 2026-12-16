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
import forms.monthlyreturns.VerifySubcontractorsFormProvider
import models.{CheckMode, NormalMode, UserAnswers}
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
import views.html.monthlyreturns.VerifySubcontractorsView

import java.util.UUID
import scala.concurrent.Future

class VerifySubcontractorsControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  lazy val verifySubcontractorsRoute =
    controllers.monthlyreturns.routes.VerifySubcontractorsController.onPageLoad(NormalMode).url

  lazy val changeVerifySubcontractorsRoute =
    controllers.monthlyreturns.routes.VerifySubcontractorsController.onPageLoad(CheckMode).url

  val formProvider = new VerifySubcontractorsFormProvider()
  val form         = formProvider()

  "VerifySubcontractors Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(userAnswersWithCisId)).build()

      running(application) {
        val request = FakeRequest(GET, verifySubcontractorsRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[VerifySubcontractorsView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, NormalMode)(request, messages(application)).toString
      }
    }

    "must prepopulate the form with 'true' when the answer exists in user answers" in {

      val userAnswers = userAnswersWithCisId.set(VerifySubcontractorsPage, true).success.value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, verifySubcontractorsRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[VerifySubcontractorsView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(true), NormalMode)(request, messages(application)).toString
      }
    }

    "must prepopulate the form with 'false' when the answer exists in user answers" in {

      val userAnswers = userAnswersWithCisId.set(VerifySubcontractorsPage, false).success.value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, verifySubcontractorsRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[VerifySubcontractorsView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form.fill(false), NormalMode)(request, messages(application)).toString
      }
    }

    "must redirect to the next page when 'false' is submitted" in {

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
          FakeRequest(POST, verifySubcontractorsRoute)
            .withFormUrlEncodedBody(("value", "false"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual onwardRoute.url
      }
    }

    "must redirect to verify subcontractors when 'true' is submitted" in {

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
          FakeRequest(POST, verifySubcontractorsRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result    = route(application, request).value
        val appConfig = application.injector.instanceOf[config.FrontendAppConfig]

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual appConfig.verifySubcontractorsUrl
      }
    }

    "must redirect to verify subcontractors when 'true' is submitted in CheckMode" in {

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
          FakeRequest(POST, changeVerifySubcontractorsRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result    = route(application, request).value
        val appConfig = application.injector.instanceOf[config.FrontendAppConfig]

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual appConfig.verifySubcontractorsUrl
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application = applicationBuilder(userAnswers = Some(userAnswersWithCisId)).build()

      running(application) {
        val request =
          FakeRequest(POST, verifySubcontractorsRoute)
            .withFormUrlEncodedBody(("value", "invalid value"))

        val boundForm = form.bind(Map("value" -> "invalid value"))

        val view = application.injector.instanceOf[VerifySubcontractorsView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, NormalMode)(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, verifySubcontractorsRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "redirect to Journey Recovery for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, verifySubcontractorsRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must prepopulate the form when the answer exists for a GET with ID" in {

      val flowId = UUID.randomUUID()
      val id     = flowId.toString

      val answersWithCisId = userAnswersWithCisId.set(CisIdPage(id), "1").success.value
      val userAnswers      = answersWithCisId.set(VerifySubcontractorsPage(id), true).success.value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .configure("features.multi-tab-enabled" -> true)
          .build()

      running(application) {
        val request = FakeRequest(
          GET,
          controllers.monthlyreturns.routes.VerifySubcontractorsController.onPageLoadWithId(flowId, NormalMode).url
        )

        val result = route(application, request).value

        val view = application.injector.instanceOf[VerifySubcontractorsView]

        val formAction =
          Some(controllers.monthlyreturns.routes.VerifySubcontractorsController.onSubmitWithId(flowId, NormalMode))

        status(result) mustEqual OK
        contentAsString(result) mustEqual
          view(form.fill(true), NormalMode, formAction)(request, messages(application)).toString
      }
    }

    "must redirect to the multi-tab verify start for this tab's cisId when 'true' is submitted with ID" in {

      val flowId = UUID.randomUUID()
      val id     = flowId.toString

      val userAnswers = userAnswersWithCisId.set(CisIdPage(id), "1").success.value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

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
            controllers.monthlyreturns.routes.VerifySubcontractorsController.onSubmitWithId(flowId, NormalMode).url
          ).withFormUrlEncodedBody(("value", "true"))

        val result    = route(application, request).value
        val appConfig = application.injector.instanceOf[config.FrontendAppConfig]

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual appConfig.verifySubcontractorsStartUrl("1")

        val capturedAnswers = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(capturedAnswers.capture())

        capturedAnswers.getValue.get(VerifySubcontractorsPage(id)).value mustEqual true
      }
    }
  }
}
