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

package handlers

import base.SpecBase
import play.api.i18n.MessagesApi
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import uk.gov.hmrc.auth.core.authorise.Predicate
import uk.gov.hmrc.auth.core.retrieve.Retrieval
import uk.gov.hmrc.auth.core.{AffinityGroup, AuthConnector, MissingBearerToken}
import uk.gov.hmrc.http.HeaderCarrier
import utils.ReferenceGenerator
import views.html.{AccessDeniedView, ErrorTemplate, PageNotFoundView, SystemErrorView}

import scala.concurrent.{ExecutionContext, Future}

class ErrorHandlerSpec extends SpecBase {

  private val agentLink = "Back to agent services"
  private val orgLink   = "Back to business tax account"

  private def authConnectorReturning(result: => Future[Option[AffinityGroup]]): AuthConnector =
    new AuthConnector {
      override def authorise[A](predicate: Predicate, retrieval: Retrieval[A])(implicit
        hc: HeaderCarrier,
        ec: ExecutionContext
      ): Future[A] = result.asInstanceOf[Future[A]]
    }

  private def errorHandler(authConnector: AuthConnector): ErrorHandler =
    new ErrorHandler(
      app.injector.instanceOf[MessagesApi],
      app.injector.instanceOf[ErrorTemplate],
      app.injector.instanceOf[PageNotFoundView],
      app.injector.instanceOf[SystemErrorView],
      app.injector.instanceOf[AccessDeniedView],
      app.injector.instanceOf[ReferenceGenerator],
      authConnector
    )(using scala.concurrent.ExecutionContext.global, applicationConfig)

  private def notFoundHtml(handler: ErrorHandler): String =
    handler.notFoundTemplate(using FakeRequest(GET, "/missing")).futureValue.body

  "ErrorHandler.notFoundTemplate" - {

    "must show the agent link for an agent" in {
      val html = notFoundHtml(errorHandler(authConnectorReturning(Future.successful(Some(AffinityGroup.Agent)))))

      html must include(agentLink)
      html must not include orgLink
    }

    "must show the organisation link for an organisation" in {
      val html =
        notFoundHtml(errorHandler(authConnectorReturning(Future.successful(Some(AffinityGroup.Organisation)))))

      html must include(orgLink)
      html must not include agentLink
    }

    "must fall back to the organisation link when the user is not signed in" in {
      val html = notFoundHtml(errorHandler(authConnectorReturning(Future.failed(new MissingBearerToken))))

      html must include(orgLink)
    }

    "must fall back to the organisation link when the auth lookup fails unexpectedly" in {
      val html = notFoundHtml(errorHandler(authConnectorReturning(Future.failed(new RuntimeException("auth down")))))

      html must include(orgLink)
    }
  }

  private def systemErrorHtml(handler: ErrorHandler): String =
    handler.internalServerErrorTemplate(using FakeRequest(GET, "/boom")).futureValue.body

  "ErrorHandler.internalServerErrorTemplate" - {

    "must show the agent link for an agent" in {
      val html = systemErrorHtml(errorHandler(authConnectorReturning(Future.successful(Some(AffinityGroup.Agent)))))

      html must include(agentLink)
      html must not include orgLink
    }

    "must show the organisation link for an organisation" in {
      val html =
        systemErrorHtml(errorHandler(authConnectorReturning(Future.successful(Some(AffinityGroup.Organisation)))))

      html must include(orgLink)
      html must not include agentLink
    }

    "must fall back to the organisation link when the auth lookup fails" in {
      val html = systemErrorHtml(errorHandler(authConnectorReturning(Future.failed(new RuntimeException("auth down")))))

      html must include(orgLink)
    }
  }
}
