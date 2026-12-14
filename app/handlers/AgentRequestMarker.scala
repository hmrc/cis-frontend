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

import models.requests.RequestUserType
import play.api.Logging
import play.api.mvc.RequestHeader
import uk.gov.hmrc.auth.core.AffinityGroup.Agent
import uk.gov.hmrc.auth.core.AuthProvider.GovernmentGateway
import uk.gov.hmrc.auth.core.retrieve.v2.Retrievals
import uk.gov.hmrc.auth.core.{AuthProviders, AuthorisedFunctions}
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.http.HeaderCarrierConverter

import scala.concurrent.{ExecutionContext, Future}

/** Error pages are rendered outside the identifier actions, so the request carries no user type. This looks up the
  * affinity group and marks agents on the request so the shared layout shows the agent links. If the lookup fails the
  * request is left unmarked, so an error page never fails because of it.
  */
trait AgentRequestMarker extends AuthorisedFunctions with Logging {

  protected def markAgent(request: RequestHeader)(implicit ec: ExecutionContext): Future[RequestHeader] =
    isAgent(request).map(agent => if (agent) request.addAttr(RequestUserType.IsAgentKey, true) else request)

  private def isAgent(request: RequestHeader)(implicit ec: ExecutionContext): Future[Boolean] = {
    given HeaderCarrier = HeaderCarrierConverter.fromRequestAndSession(request, request.session)
    authorised(AuthProviders(GovernmentGateway))
      .retrieve(Retrievals.affinityGroup)(affinityGroup => Future.successful(affinityGroup.contains(Agent)))
      .recover { case ex =>
        logger.info(s"[AgentRequestMarker] - could not determine affinity group: ${ex.getClass.getSimpleName}")
        false
      }
  }
}
