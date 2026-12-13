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

package handlers

import config.FrontendAppConfig
import models.requests.RequestUserType
import play.api.Logging
import utils.ReferenceGenerator
import javax.inject.{Inject, Singleton}
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.RequestHeader
import play.twirl.api.Html
import uk.gov.hmrc.auth.core.AffinityGroup.Agent
import uk.gov.hmrc.auth.core.AuthProvider.GovernmentGateway
import uk.gov.hmrc.auth.core.retrieve.v2.Retrievals
import uk.gov.hmrc.auth.core.{AuthConnector, AuthProviders, AuthorisedFunctions}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.http.HeaderCarrierConverter
import uk.gov.hmrc.play.bootstrap.frontend.http.FrontendErrorHandler
import views.html.{AccessDeniedView, ErrorTemplate, PageNotFoundView, SystemErrorView}

import scala.concurrent.{ExecutionContext, Future}

@Singleton
class ErrorHandler @Inject() (
  val messagesApi: MessagesApi,
  view: ErrorTemplate,
  notFoundView: PageNotFoundView,
  systemErrorView: SystemErrorView,
  accessDeniedView: AccessDeniedView,
  referenceGenerator: ReferenceGenerator,
  override val authConnector: AuthConnector
)(implicit val ec: ExecutionContext, appConfig: FrontendAppConfig)
    extends FrontendErrorHandler
    with I18nSupport
    with AuthorisedFunctions
    with Logging {

  override def standardErrorTemplate(pageTitle: String, heading: String, message: String)(implicit
    request: RequestHeader
  ): Future[Html] =
    Future.successful(view(pageTitle, heading, message))

  /** Error pages are rendered outside the identifier actions, so the request carries no user type. Look up the affinity
    * group and mark agents on the request so the shared layout shows the agent links.
    */
  private def markAgent(request: RequestHeader): Future[RequestHeader] =
    isAgent(request).map(agent => if (agent) request.addAttr(RequestUserType.IsAgentKey, true) else request)

  override def notFoundTemplate(implicit request: RequestHeader): Future[Html] =
    markAgent(request).map(viewRequest => notFoundView()(viewRequest, appConfig, messagesApi.preferred(viewRequest)))

  private def isAgent(request: RequestHeader): Future[Boolean] = {
    given HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
    authorised(AuthProviders(GovernmentGateway))
      .retrieve(Retrievals.affinityGroup)(affinityGroup => Future.successful(affinityGroup.contains(Agent)))
      .recover { case ex =>
        logger.info(
          s"[ErrorHandler] - could not determine affinity group: ${ex.getClass.getSimpleName}"
        )
        false
      }
  }

  override def internalServerErrorTemplate(implicit request: RequestHeader): Future[Html] = {
    val referenceNumber = referenceGenerator.generateReference()
    logger.error(s"CIS internal server error. Reference number: $referenceNumber")
    markAgent(request).map(viewRequest =>
      systemErrorView(referenceNumber)(viewRequest, appConfig, messagesApi.preferred(viewRequest))
    )
  }

  override def fallbackClientErrorTemplate(implicit request: RequestHeader): Future[Html] =
    Future.successful(accessDeniedView())
}
