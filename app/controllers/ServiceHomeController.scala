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

package controllers

import config.FrontendAppConfig
import controllers.actions.{DataRetrievalAction, IdentifierAction}
import pages.monthlyreturns.CisIdPage
import play.api.Logging
import play.api.i18n.I18nSupport
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import play.utils.UriEncoding
import services.CisTaxpayerService
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}
import scala.util.control.NonFatal

class ServiceHomeController @Inject() (
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  cisTaxpayerService: CisTaxpayerService,
  appConfig: FrontendAppConfig,
  val controllerComponents: MessagesControllerComponents
)(implicit ec: ExecutionContext)
    extends FrontendBaseController
    with I18nSupport
    with Logging {

  def onPageLoad(cisId: Option[String] = None): Action[AnyContent] =
    cisId match {
      case Some(id) =>
        identify.async { implicit request =>
          if (!request.isAgent) {
            Future.successful(Redirect(appConfig.constructionIndustryOrgAccountUrl))
          } else if (id.isBlank) {
            Future.successful(Redirect(appConfig.agentClientListUrl))
          } else {
            cisTaxpayerService
              .findForAgent(id)
              .map {
                case Some(_) => Redirect(agentAccountUrl(id))
                case None    => Redirect(appConfig.agentClientListUrl)
              }
              .recover { case NonFatal(ex) =>
                logger.error(s"[ServiceHomeController][onPageLoad] - Failed to resolve authorised client <$id>", ex)
                Redirect(appConfig.agentClientListUrl)
              }
          }
        }

      case None =>
        (identify andThen getData) { implicit request =>
          if (!request.isAgent) {
            Redirect(appConfig.constructionIndustryOrgAccountUrl)
          } else if (appConfig.multiTabEnabled) {
            Redirect(appConfig.agentClientListUrl)
          } else {
            request.userAnswers
              .flatMap(_.get(CisIdPage))
              .filterNot(_.isBlank)
              .map(id => Redirect(agentAccountUrl(id)))
              .getOrElse {
                logger.error("[ServiceHomeController][onPageLoad] - CisIdPage missing from user answers for agent")
                Redirect(appConfig.agentClientListUrl)
              }
          }
        }
    }

  private def agentAccountUrl(cisId: String): String =
    s"${appConfig.constructionIndustryAgentAccountUrl}${UriEncoding.encodePathSegment(cisId, "UTF-8")}"
}
