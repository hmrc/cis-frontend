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

package controllers

import base.SpecBase
import org.mockito.Mockito.*
import org.scalatest.matchers.must.Matchers
import play.api.i18n.MessagesApi
import play.api.inject.bind
import play.api.mvc.MessagesControllerComponents
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.authorise.Predicate
import uk.gov.hmrc.auth.core.retrieve.Retrieval
import uk.gov.hmrc.auth.core.{AffinityGroup, AuthConnector, MissingBearerToken}
import uk.gov.hmrc.http.HeaderCarrier
import utils.{ReferenceGenerator, ReferenceGeneratorImpl}
import views.html.SystemErrorView

import scala.concurrent.{ExecutionContext, Future}

class SystemErrorControllerSpec extends SpecBase with Matchers {

  private val agentLink = "Back to agent services"
  private val orgLink   = "Back to business tax account"

  private def authConnectorReturning(result: => Future[Option[AffinityGroup]]): AuthConnector =
    new AuthConnector {
      override def authorise[A](predicate: Predicate, retrieval: Retrieval[A])(implicit
        hc: HeaderCarrier,
        ec: ExecutionContext
      ): Future[A] = result.asInstanceOf[Future[A]]
    }

  private def controller(authConnector: AuthConnector): SystemErrorController =
    new SystemErrorController(
      app.injector.instanceOf[MessagesApi],
      app.injector.instanceOf[MessagesControllerComponents],
      app.injector.instanceOf[SystemErrorView],
      app.injector.instanceOf[ReferenceGenerator],
      authConnector
    )(using applicationConfig, scala.concurrent.ExecutionContext.global)

  private def pageHtml(authConnector: AuthConnector): String =
    contentAsString(
      controller(authConnector).onPageLoad()(FakeRequest(GET, "/subcontractor/system-error/there-is-a-problem"))
    )

  "SystemError Controller" - {

    "must return OK and the correct view for a GET" in {

      val mockReferenceGenerator = mock(classOf[ReferenceGeneratorImpl])
      val expectedReference      = "YVN4HLUEHAUXVOB8"

      when(mockReferenceGenerator.generateReference()).thenReturn(expectedReference)

      val application = applicationBuilder(userAnswers = Some(emptyUserAnswers))
        .overrides(bind[ReferenceGenerator].toInstance(mockReferenceGenerator))
        .build()

      running(application) {
        val request = FakeRequest(GET, routes.SystemErrorController.onPageLoad().url)

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) must include(expectedReference)
      }
    }

    "must show the agent link for an agent" in {
      val html = pageHtml(authConnectorReturning(Future.successful(Some(AffinityGroup.Agent))))

      html must include(agentLink)
      html must not include orgLink
    }

    "must show the organisation link for an organisation" in {
      val html = pageHtml(authConnectorReturning(Future.successful(Some(AffinityGroup.Organisation))))

      html must include(orgLink)
      html must not include agentLink
    }

    "must fall back to the organisation link when the user is not signed in" in {
      pageHtml(authConnectorReturning(Future.failed(new MissingBearerToken))) must include(orgLink)
    }

    "must still render the page when the auth lookup fails unexpectedly" in {
      pageHtml(authConnectorReturning(Future.failed(new RuntimeException("auth down")))) must include(orgLink)
    }
  }
}
