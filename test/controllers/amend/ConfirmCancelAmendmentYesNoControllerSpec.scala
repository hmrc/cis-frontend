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
import config.FrontendAppConfig
import forms.amend.ConfirmCancelAmendmentYesNoFormProvider
import models.{NormalMode, UserAnswers}
import models.ReturnType.MonthlyAmendedStandardReturn
import models.amend.DeleteUnsubmittedMonthlyReturnRequest
import models.monthlyreturns.{MonthlyReturnDetails, MonthlyReturnResponse}
import models.agent.AgentClientData
import navigation.{FakeNavigator, Navigator}
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar
import pages.amend.ConfirmCancelAmendmentYesNoPage
import pages.monthlyreturns.*
import pages.agent.AgentClientDataPage
import play.api.Application
import play.api.data.Form
import play.api.http.Status.{NOT_FOUND, PRECONDITION_FAILED}
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.{AmendMonthlyReturnService, FormpRdsReconcileService, MonthlyReturnService}
import uk.gov.hmrc.http.{HeaderCarrier, UpstreamErrorResponse}
import views.html.amend.ConfirmCancelAmendmentYesNoView

import java.util.UUID
import java.time.LocalDate
import scala.concurrent.Future

class ConfirmCancelAmendmentYesNoControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val formProvider        = new ConfirmCancelAmendmentYesNoFormProvider()
  val form: Form[Boolean] = formProvider()

  lazy val confirmCancelAmendmentYesNoRoute: String =
    routes.ConfirmCancelAmendmentYesNoController.onPageLoad().url

  private val monthYear: String = "April 2026"
  private val cisId: String     = "1"

  private val userAnswersWithDate = emptyUserAnswers
    .set(CisIdPage, cisId)
    .success
    .value
    .set(DateConfirmPaymentsPage, LocalDate.of(2026, 4, 1))
    .success
    .value

  private val userAnswersWithCisIdOnly = emptyUserAnswers
    .set(CisIdPage, cisId)
    .success
    .value

  private val cancellableMonthlyReturnResponse =
    MonthlyReturnResponse(
      monthlyReturnList = Seq(
        MonthlyReturnDetails(
          monthlyReturnId = 1L,
          taxYear = 2026,
          taxMonth = 4,
          nilReturnIndicator = None,
          decEmpStatusConsidered = None,
          decAllSubsVerified = None,
          decInformationCorrect = None,
          decNoMoreSubPayments = None,
          decNilReturnNoPayments = None,
          status = Some("STARTED"),
          lastUpdate = None,
          amendment = Some("Y"),
          supersededBy = None
        )
      )
    )

  private def monthlyReturnServiceMock(
    response: MonthlyReturnResponse = cancellableMonthlyReturnResponse
  ): MonthlyReturnService = {
    val service = mock[MonthlyReturnService]

    when(service.retrieveAllMonthlyReturns(any[String]())(using any[HeaderCarrier]))
      .thenReturn(Future.successful(response))

    service
  }

  // Multi-tab
  private def scopedAnswers(flowId: UUID): UserAnswers = {
    val id = flowId.toString

    emptyUserAnswers
      .setOrException(CisIdPage(id), cisId)
      .setOrException(DateConfirmPaymentsPage(id), LocalDate.of(2026, 4, 1))
      .setOrException(ReturnTypePage(id), MonthlyAmendedStandardReturn)
  }

  private def scopedGetUrl(flowId: UUID): String =
    routes.ConfirmCancelAmendmentYesNoController.onPageLoadWithId(flowId).url

  private def scopedPostUrl(flowId: UUID): String =
    routes.ConfirmCancelAmendmentYesNoController.onSubmitWithId(flowId).url

  private def scopedApplication(
    userAnswers: UserAnswers,
    monthlyReturnService: MonthlyReturnService = monthlyReturnServiceMock(),
    amendService: AmendMonthlyReturnService = mock[AmendMonthlyReturnService],
    reconcileService: FormpRdsReconcileService = mock[FormpRdsReconcileService],
    isAgent: Boolean = false
  ): (Application, SessionRepository) = {
    val repository = mock[SessionRepository]

    when(repository.set(any[UserAnswers]))
      .thenReturn(Future.successful(true))

    val application = applicationBuilder(
      userAnswers = Some(userAnswers),
      isAgent = isAgent,
      formpRdsReconcileService = reconcileService
    )
      .configure("features.multi-tab-enabled" -> true)
      .overrides(
        bind[SessionRepository].toInstance(repository),
        bind[MonthlyReturnService].toInstance(monthlyReturnService),
        bind[AmendMonthlyReturnService].toInstance(amendService)
      )
      .build()

    (application, repository)
  }

  "ConfirmCancelAmendmentYesNo Controller" - {

    "must return OK and the correct view for a GET" in {

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithDate))
          .overrides(
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock()),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request = FakeRequest(GET, confirmCancelAmendmentYesNoRoute)

        val result = route(application, request).value

        val view = application.injector.instanceOf[ConfirmCancelAmendmentYesNoView]

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, monthYear)(request, messages(application)).toString
      }
    }

    "must clear any previously answered Yes/No selection and show an empty form on a GET" in {

      val userAnswers = userAnswersWithDate
        .set(ConfirmCancelAmendmentYesNoPage, true)
        .success
        .value

      val mockSessionRepository = mock[SessionRepository]
      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock()),
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {
        val request = FakeRequest(GET, confirmCancelAmendmentYesNoRoute)

        val view = application.injector.instanceOf[ConfirmCancelAmendmentYesNoView]

        val result = route(application, request).value

        status(result) mustEqual OK
        contentAsString(result) mustEqual view(form, monthYear)(request, messages(application)).toString

        val answersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])
        verify(mockSessionRepository).set(answersCaptor.capture())
        answersCaptor.getValue.get(ConfirmCancelAmendmentYesNoPage) mustBe None
      }
    }

    "must redirect to the next page when valid data is submitted" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithDate))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock())
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "false"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController.onPageLoad(NormalMode).url
      }
    }

    "must delete unsubmitted monthly return when Yes is submitted" in {
      val mockSessionRepository   = mock[SessionRepository]
      val mockAmendMonthlyService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      when(
        mockAmendMonthlyService.deleteUnsubmittedMonthlyReturn(any[DeleteUnsubmittedMonthlyReturnRequest]())(
          any()
        )
      ) thenReturn Future.successful(())

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value
        .set(DateConfirmPaymentsPage, LocalDate.of(2026, 4, 1))
        .success
        .value
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers))
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyService),
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock())
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        val appConfig = application.injector.instanceOf[FrontendAppConfig]

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual appConfig.returnsLandingPageUrl(cisId, None)
      }
    }

    "must run the FORMP/RDS reconciliation with the correct arguments before deleting on the happy path" in {
      val mockSessionRepository   = mock[SessionRepository]
      val mockAmendMonthlyService = mock[AmendMonthlyReturnService]
      val mockReconcile           = mock[FormpRdsReconcileService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      when(mockReconcile.reconcile(any(), any(), any())(any[HeaderCarrier]))
        .thenReturn(Future.unit)

      when(
        mockAmendMonthlyService.deleteUnsubmittedMonthlyReturn(any[DeleteUnsubmittedMonthlyReturnRequest]())(
          any()
        )
      ) thenReturn Future.successful(())

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value
        .set(DateConfirmPaymentsPage, LocalDate.of(2026, 4, 1))
        .success
        .value
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers), formpRdsReconcileService = mockReconcile)
          .overrides(
            bind[Navigator].toInstance(new FakeNavigator(onwardRoute)),
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyService),
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock())
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        val appConfig = application.injector.instanceOf[FrontendAppConfig]

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual appConfig.returnsLandingPageUrl(cisId, None)

        val order = org.mockito.Mockito.inOrder(mockReconcile, mockAmendMonthlyService)
        order
          .verify(mockReconcile)
          .reconcile(eqTo(cisId), eqTo("taxOfficeNumber"), eqTo("taxOfficeReference"))(any[HeaderCarrier])
        order
          .verify(mockAmendMonthlyService)
          .deleteUnsubmittedMonthlyReturn(any[DeleteUnsubmittedMonthlyReturnRequest]())(any())
      }
    }

    "must run the FORMP/RDS reconciliation before deleting and not delete when contractor known facts are missing" in {
      val mockSessionRepository   = mock[SessionRepository]
      val mockAmendMonthlyService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val failingReconcile = new FormpRdsReconcileService {
        override def reconcile(instanceId: String, taxOfficeNumber: String, taxOfficeReference: String)(implicit
          hc: HeaderCarrier
        ): Future[Unit] =
          Future.failed(UpstreamErrorResponse("missing", PRECONDITION_FAILED, PRECONDITION_FAILED))
      }

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value
        .set(DateConfirmPaymentsPage, LocalDate.of(2026, 4, 1))
        .success
        .value
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers), formpRdsReconcileService = failingReconcile)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyService),
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock())
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad().url

        verify(mockAmendMonthlyService, never).deleteUnsubmittedMonthlyReturn(
          any[DeleteUnsubmittedMonthlyReturnRequest]()
        )(any())
      }
    }

    "must run the FORMP/RDS reconciliation before deleting and not delete when contractor known facts are not found" in {
      val mockSessionRepository   = mock[SessionRepository]
      val mockAmendMonthlyService = mock[AmendMonthlyReturnService]

      when(mockSessionRepository.set(any())) thenReturn Future.successful(true)

      val failingReconcile = new FormpRdsReconcileService {
        override def reconcile(instanceId: String, taxOfficeNumber: String, taxOfficeReference: String)(implicit
          hc: HeaderCarrier
        ): Future[Unit] =
          Future.failed(UpstreamErrorResponse("not found", NOT_FOUND, NOT_FOUND))
      }

      val userAnswers = emptyUserAnswers
        .set(CisIdPage, cisId)
        .success
        .value
        .set(DateConfirmPaymentsPage, LocalDate.of(2026, 4, 1))
        .success
        .value
        .set(ReturnTypePage, MonthlyAmendedStandardReturn)
        .success
        .value

      val application =
        applicationBuilder(userAnswers = Some(userAnswers), formpRdsReconcileService = failingReconcile)
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository),
            bind[AmendMonthlyReturnService].toInstance(mockAmendMonthlyService),
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock())
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad().url

        verify(mockAmendMonthlyService, never).deleteUnsubmittedMonthlyReturn(
          any[DeleteUnsubmittedMonthlyReturnRequest]()
        )(any())
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithDate))
          .overrides(
            bind[MonthlyReturnService].toInstance(monthlyReturnServiceMock())
          )
          .build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", ""))

        val boundForm = form.bind(Map("value" -> ""))

        val view = application.injector.instanceOf[ConfirmCancelAmendmentYesNoView]

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST
        contentAsString(result) mustEqual view(boundForm, monthYear)(request, messages(application)).toString
      }
    }

    "must redirect to Journey Recovery for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, confirmCancelAmendmentYesNoRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "true"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a GET when monthYear is missing" in {
      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisIdOnly)).build()

      running(application) {
        val request = FakeRequest(GET, confirmCancelAmendmentYesNoRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a POST when monthYear is missing" in {
      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisIdOnly)).build()

      running(application) {
        val request =
          FakeRequest(POST, confirmCancelAmendmentYesNoRoute)
            .withFormUrlEncodedBody(("value", "false"))

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a GET when monthly return status is not STARTED or VALIDATED" in {

      val nonCancellableMonthlyReturnResponse =
        cancellableMonthlyReturnResponse.copy(
          monthlyReturnList = Seq(
            cancellableMonthlyReturnResponse.monthlyReturnList.head.copy(
              status = Some("SUBMITTED")
            )
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithDate))
          .overrides(
            bind[MonthlyReturnService].toInstance(
              monthlyReturnServiceMock(nonCancellableMonthlyReturnResponse)
            )
          )
          .build()

      running(application) {
        val request = FakeRequest(GET, confirmCancelAmendmentYesNoRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    "must redirect to Journey Recovery for a GET when monthly return is not an amendment" in {

      val nonAmendmentMonthlyReturnResponse =
        cancellableMonthlyReturnResponse.copy(
          monthlyReturnList = Seq(
            cancellableMonthlyReturnResponse.monthlyReturnList.head.copy(
              amendment = Some("N")
            )
          )
        )

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithDate))
          .overrides(
            bind[MonthlyReturnService].toInstance(
              monthlyReturnServiceMock(nonAmendmentMonthlyReturnResponse)
            )
          )
          .build()

      running(application) {
        val request = FakeRequest(GET, confirmCancelAmendmentYesNoRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.JourneyRecoveryController.onPageLoad().url
      }
    }

    // Multi-tab
    "in a UUID-scoped journey" - {

      "must return OK with the scoped form action and clear only the current confirmation answer" in {
        val flowId  = UUID.randomUUID()
        val id      = flowId.toString
        val otherId = UUID.randomUUID().toString

        val userAnswers = scopedAnswers(flowId)
          .setOrException(ConfirmCancelAmendmentYesNoPage(id), true)
          .setOrException(ConfirmCancelAmendmentYesNoPage(otherId), true)
          .setOrException(ConfirmCancelAmendmentYesNoPage, true)

        val monthlyReturnService = monthlyReturnServiceMock()

        val (application, repository) =
          scopedApplication(userAnswers, monthlyReturnService)

        running(application) {
          val request = FakeRequest(GET, scopedGetUrl(flowId))
          val result  = route(application, request).value
          val view    = application.injector.instanceOf[ConfirmCancelAmendmentYesNoView]

          status(result) mustEqual OK

          contentAsString(result) mustEqual view(
            form,
            monthYear,
            Some(routes.ConfirmCancelAmendmentYesNoController.onSubmitWithId(flowId))
          )(request, messages(application)).toString

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(repository).set(captor.capture())

          val saved = captor.getValue

          saved.get(ConfirmCancelAmendmentYesNoPage(id)) mustBe None
          saved.get(ConfirmCancelAmendmentYesNoPage(otherId)) mustBe Some(true)
          saved.get(ConfirmCancelAmendmentYesNoPage) mustBe Some(true)

          verify(monthlyReturnService)
            .retrieveAllMonthlyReturns(eqTo(cisId))(any[HeaderCarrier])
        }
      }

      "must return Bad Request with the scoped form action when invalid data is submitted" in {
        val flowId = UUID.randomUUID()

        val amendService     = mock[AmendMonthlyReturnService]
        val reconcileService = mock[FormpRdsReconcileService]

        val (application, repository) = scopedApplication(
          scopedAnswers(flowId),
          amendService = amendService,
          reconcileService = reconcileService
        )

        running(application) {
          val request = FakeRequest(POST, scopedPostUrl(flowId))
            .withFormUrlEncodedBody(("value", ""))

          val result    = route(application, request).value
          val boundForm = form.bind(Map("value" -> ""))
          val view      = application.injector.instanceOf[ConfirmCancelAmendmentYesNoView]

          status(result) mustEqual BAD_REQUEST

          contentAsString(result) mustEqual view(
            boundForm,
            monthYear,
            Some(routes.ConfirmCancelAmendmentYesNoController.onSubmitWithId(flowId))
          )(request, messages(application)).toString

          verify(repository, never()).set(any[UserAnswers])
          verifyNoInteractions(amendService, reconcileService)
        }
      }

      "must redirect to scoped SubcontractorDetailsAdded without deleting the amendment when No is submitted" in {
        val flowId  = UUID.randomUUID()
        val id      = flowId.toString
        val otherId = UUID.randomUUID().toString

        val userAnswers = scopedAnswers(flowId)
          .setOrException(ConfirmCancelAmendmentYesNoPage(otherId), true)
          .setOrException(ConfirmCancelAmendmentYesNoPage, true)

        val amendService     = mock[AmendMonthlyReturnService]
        val reconcileService = mock[FormpRdsReconcileService]

        val (application, repository) = scopedApplication(
          userAnswers,
          amendService = amendService,
          reconcileService = reconcileService
        )

        running(application) {
          val request = FakeRequest(POST, scopedPostUrl(flowId))
            .withFormUrlEncodedBody(("value", "false"))

          val result = route(application, request).value

          status(result) mustEqual SEE_OTHER

          redirectLocation(result).value mustEqual
            controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
              .onPageLoadWithId(flowId, NormalMode)
              .url

          val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

          verify(repository).set(captor.capture())

          val saved = captor.getValue

          saved.get(ConfirmCancelAmendmentYesNoPage(id)) mustBe Some(false)
          saved.get(ConfirmCancelAmendmentYesNoPage(otherId)) mustBe Some(true)
          saved.get(ConfirmCancelAmendmentYesNoPage) mustBe Some(true)

          saved.get(DateConfirmPaymentsPage(id)) mustBe Some(LocalDate.of(2026, 4, 1))

          verifyNoInteractions(amendService, reconcileService)
        }
      }

      Seq(false, true).foreach { isAgent =>
        s"must reconcile and delete only the scoped amendment when Yes is submitted and isAgent is $isAgent" in {
          val flowId  = UUID.randomUUID()
          val id      = flowId.toString
          val otherId = UUID.randomUUID().toString

          val userAnswers = scopedAnswers(flowId)
            .setOrException(ContractorNamePage(id), "Current Contractor")
            .setOrException(
              AgentClientDataPage(id),
              AgentClientData(cisId, "123", "AB456", Some("Current Contractor"))
            )
            .setOrException(CisIdPage(otherId), "2")
            .setOrException(DateConfirmPaymentsPage(otherId), LocalDate.of(2026, 5, 1))
            .setOrException(ReturnTypePage(otherId), MonthlyAmendedStandardReturn)
            .setOrException(ConfirmCancelAmendmentYesNoPage(otherId), false)
            .setOrException(
              AgentClientDataPage(otherId),
              AgentClientData("2", "456", "CD789", Some("Other Contractor"))
            )
            .setOrException(CisIdPage, "3")
            .setOrException(DateConfirmPaymentsPage, LocalDate.of(2026, 6, 1))
            .setOrException(ReturnTypePage, models.ReturnType.MonthlyStandardReturn)
            .setOrException(ContractorNamePage, "Legacy Contractor")
            .setOrException(ConfirmCancelAmendmentYesNoPage, false)
            .setOrException(
              AgentClientDataPage,
              AgentClientData("3", "789", "EF123", Some("Legacy Contractor"))
            )

          val amendService         = mock[AmendMonthlyReturnService]
          val reconcileService     = mock[FormpRdsReconcileService]
          val monthlyReturnService = monthlyReturnServiceMock()

          when(reconcileService.reconcile(any(), any(), any())(any[HeaderCarrier]))
            .thenReturn(Future.unit)

          when(
            amendService.deleteUnsubmittedMonthlyReturn(
              any[DeleteUnsubmittedMonthlyReturnRequest]()
            )(any[HeaderCarrier])
          ).thenReturn(Future.unit)

          val (application, repository) = scopedApplication(
            userAnswers,
            monthlyReturnService = monthlyReturnService,
            amendService = amendService,
            reconcileService = reconcileService,
            isAgent = isAgent
          )

          running(application) {
            val request = FakeRequest(POST, scopedPostUrl(flowId))
              .withFormUrlEncodedBody(("value", "true"))

            val result    = route(application, request).value
            val appConfig = application.injector.instanceOf[FrontendAppConfig]

            status(result) mustEqual SEE_OTHER

            redirectLocation(result).value mustEqual
              appConfig.returnsLandingPageUrl(cisId, Some("Current Contractor"))

            val expectedTaxOfficeNumber =
              if (isAgent) "123" else "taxOfficeNumber"

            val expectedTaxOfficeReference =
              if (isAgent) "AB456" else "taxOfficeReference"

            val order = org.mockito.Mockito.inOrder(reconcileService, amendService)

            order
              .verify(reconcileService)
              .reconcile(
                eqTo(cisId),
                eqTo(expectedTaxOfficeNumber),
                eqTo(expectedTaxOfficeReference)
              )(any[HeaderCarrier])

            val deleteCaptor =
              ArgumentCaptor.forClass(classOf[DeleteUnsubmittedMonthlyReturnRequest])

            order
              .verify(amendService)
              .deleteUnsubmittedMonthlyReturn(deleteCaptor.capture())(any[HeaderCarrier])

            deleteCaptor.getValue mustBe DeleteUnsubmittedMonthlyReturnRequest(
              instanceId = cisId,
              taxYear = 2026,
              taxMonth = 4,
              amendment = "Y"
            )

            verify(monthlyReturnService)
              .retrieveAllMonthlyReturns(eqTo(cisId))(any[HeaderCarrier])

            val answersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])

            verify(repository).set(answersCaptor.capture())

            val saved = answersCaptor.getValue

            saved.get(ConfirmCancelAmendmentYesNoPage(id)) mustBe Some(true)
            saved.get(ConfirmCancelAmendmentYesNoPage(otherId)) mustBe Some(false)
            saved.get(ConfirmCancelAmendmentYesNoPage) mustBe Some(false)

            saved.get(CisIdPage(otherId)) mustBe Some("2")
            saved.get(CisIdPage) mustBe Some("3")

            saved.get(DateConfirmPaymentsPage(id)) mustBe
              Some(LocalDate.of(2026, 4, 1))

            saved.get(DateConfirmPaymentsPage(otherId)) mustBe
              Some(LocalDate.of(2026, 5, 1))

            saved.get(DateConfirmPaymentsPage) mustBe
              Some(LocalDate.of(2026, 6, 1))
          }
        }
      }

      "must redirect to JourneyRecovery when the scoped tax period is missing even if a legacy date exists" in {
        val flowId = UUID.randomUUID()
        val id     = flowId.toString

        val userAnswers = scopedAnswers(flowId)
          .remove(DateConfirmPaymentsPage(id))
          .get
          .setOrException(DateConfirmPaymentsPage, LocalDate.of(2026, 4, 1))

        val monthlyReturnService = mock[MonthlyReturnService]
        val amendService         = mock[AmendMonthlyReturnService]
        val reconcileService     = mock[FormpRdsReconcileService]

        val (application, repository) = scopedApplication(
          userAnswers,
          monthlyReturnService = monthlyReturnService,
          amendService = amendService,
          reconcileService = reconcileService
        )

        running(application) {
          val getResult =
            route(application, FakeRequest(GET, scopedGetUrl(flowId))).value

          status(getResult) mustEqual SEE_OTHER
          redirectLocation(getResult).value mustEqual
            controllers.routes.JourneyRecoveryController.onPageLoad().url

          val postResult = route(
            application,
            FakeRequest(POST, scopedPostUrl(flowId))
              .withFormUrlEncodedBody(("value", "true"))
          ).value

          status(postResult) mustEqual SEE_OTHER
          redirectLocation(postResult).value mustEqual
            controllers.routes.JourneyRecoveryController.onPageLoad().url

          verify(repository, never()).set(any[UserAnswers])

          verifyNoInteractions(
            monthlyReturnService,
            amendService,
            reconcileService
          )
        }
      }

      Seq(
        ("SUBMITTED", "Y"),
        ("STARTED", "N")
      ).foreach { case (returnStatus, amendment) =>
        s"must not allow scoped cancellation when status is $returnStatus and amendment is $amendment" in {
          val flowId = UUID.randomUUID()

          val response = cancellableMonthlyReturnResponse.copy(
            monthlyReturnList = Seq(
              cancellableMonthlyReturnResponse.monthlyReturnList.head.copy(
                status = Some(returnStatus),
                amendment = Some(amendment)
              )
            )
          )

          val amendService     = mock[AmendMonthlyReturnService]
          val reconcileService = mock[FormpRdsReconcileService]

          val (application, repository) = scopedApplication(
            scopedAnswers(flowId),
            monthlyReturnService = monthlyReturnServiceMock(response),
            amendService = amendService,
            reconcileService = reconcileService
          )

          running(application) {
            val getResult =
              route(application, FakeRequest(GET, scopedGetUrl(flowId))).value

            status(getResult) mustEqual SEE_OTHER
            redirectLocation(getResult).value mustEqual
              controllers.routes.JourneyRecoveryController.onPageLoad().url

            val postResult = route(
              application,
              FakeRequest(POST, scopedPostUrl(flowId))
                .withFormUrlEncodedBody(("value", "true"))
            ).value

            status(postResult) mustEqual SEE_OTHER
            redirectLocation(postResult).value mustEqual
              controllers.routes.JourneyRecoveryController.onPageLoad().url

            verify(repository, never()).set(any[UserAnswers])
            verifyNoInteractions(amendService, reconcileService)
          }
        }
      }

      Seq(PRECONDITION_FAILED, NOT_FOUND).foreach { errorStatus =>
        s"must not delete the scoped amendment when reconciliation fails with $errorStatus" in {
          val flowId = UUID.randomUUID()

          val amendService     = mock[AmendMonthlyReturnService]
          val reconcileService = mock[FormpRdsReconcileService]

          when(reconcileService.reconcile(any(), any(), any())(any[HeaderCarrier]))
            .thenReturn(
              Future.failed(
                UpstreamErrorResponse("Missing known facts", errorStatus, errorStatus)
              )
            )

          val (application, _) = scopedApplication(
            scopedAnswers(flowId),
            amendService = amendService,
            reconcileService = reconcileService
          )

          running(application) {
            val request = FakeRequest(POST, scopedPostUrl(flowId))
              .withFormUrlEncodedBody(("value", "true"))

            val result = route(application, request).value

            status(result) mustEqual SEE_OTHER

            redirectLocation(result).value mustEqual
              controllers.routes.UnauthorisedOrganisationAffinityController.onPageLoad().url

            verifyNoInteractions(amendService)
          }
        }
      }
    }
  }
}
