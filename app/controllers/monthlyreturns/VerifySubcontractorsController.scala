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

import config.FrontendAppConfig
import controllers.actions.*
import forms.monthlyreturns.VerifySubcontractorsFormProvider
import models.Mode
import navigation.Navigator
import pages.monthlyreturns.{CisIdPage, VerifySubcontractorsPage}
import play.api.data.Form
import play.api.i18n.{I18nSupport, MessagesApi}
import play.api.mvc.{Action, AnyContent, MessagesControllerComponents}
import repositories.SessionRepository
import uk.gov.hmrc.play.bootstrap.frontend.controller.FrontendBaseController
import views.html.monthlyreturns.VerifySubcontractorsView

import javax.inject.Inject
import java.util.UUID
import scala.concurrent.{ExecutionContext, Future}

class VerifySubcontractorsController @Inject() (
  override val messagesApi: MessagesApi,
  sessionRepository: SessionRepository,
  navigator: Navigator,
  identify: IdentifierAction,
  getData: DataRetrievalAction,
  requireData: DataRequiredAction,
  requireCisId: CisIdRequiredAction,
  formProvider: VerifySubcontractorsFormProvider,
  multiTabAction: MultiTabAction,
  val controllerComponents: MessagesControllerComponents,
  view: VerifySubcontractorsView
)(implicit ec: ExecutionContext, appConfig: FrontendAppConfig)
    extends FrontendBaseController
    with I18nSupport {

  val form: Form[Boolean] = formProvider()

  def onPageLoad(mode: Mode): Action[AnyContent] = (identify andThen getData andThen requireData andThen requireCisId) {
    implicit request =>
      val preparedForm = request.userAnswers.get(VerifySubcontractorsPage) match {
        case None        => form
        case Some(value) => form.fill(value)
      }

      Ok(view(preparedForm, mode))
  }

  def onPageLoadWithId(flowId: UUID, mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen multiTabAction.forJourney(flowId)) { implicit request =>
      val subJourneyId = flowId.toString
      val preparedForm = request.userAnswers.get(VerifySubcontractorsPage(subJourneyId)) match {
        case None        => form
        case Some(value) => form.fill(value)
      }
      val formAction   =
        Some(controllers.monthlyreturns.routes.VerifySubcontractorsController.onSubmitWithId(flowId, mode))

      Ok(view(preparedForm, mode, formAction))
    }

  def onSubmit(mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen requireCisId).async { implicit request =>
      form
        .bindFromRequest()
        .fold(
          formWithErrors => Future.successful(BadRequest(view(formWithErrors, mode))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(request.userAnswers.set(VerifySubcontractorsPage, value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield value match {
              case true  => Redirect(appConfig.verifySubcontractorsUrl)
              case false => Redirect(navigator.nextPage(VerifySubcontractorsPage, mode, request.userAnswers))
            }
        )
    }

  def onSubmitWithId(flowId: UUID, mode: Mode): Action[AnyContent] =
    (identify andThen getData andThen requireData andThen multiTabAction.forJourney(flowId)).async { implicit request =>
      val subJourneyId = flowId.toString
      val formAction   =
        Some(controllers.monthlyreturns.routes.VerifySubcontractorsController.onSubmitWithId(flowId, mode))
      form
        .bindFromRequest()
        .fold(
          formWithErrors => Future.successful(BadRequest(view(formWithErrors, mode, formAction))),
          value =>
            for {
              updatedAnswers <- Future.fromTry(request.userAnswers.set(VerifySubcontractorsPage(subJourneyId), value))
              _              <- sessionRepository.set(updatedAnswers)
            } yield value match {
              case true  =>
                // Stay in multi-tab: start a new verify flow for this tab's client rather than the single-tab route.
                Redirect(
                  updatedAnswers
                    .get(CisIdPage(subJourneyId))
                    .filterNot(_.isBlank)
                    .map(appConfig.verifySubcontractorsStartUrl)
                    .getOrElse(appConfig.verifySubcontractorsUrl)
                )
              case false =>
                Redirect(navigator.nextPage(flowId, VerifySubcontractorsPage(subJourneyId), mode, updatedAnswers))
            }
        )
    }
}
