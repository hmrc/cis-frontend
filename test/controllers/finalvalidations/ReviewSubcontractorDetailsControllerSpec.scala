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

package controllers.finalvalidations

import base.SpecBase
import models.CheckMode
import models.UserAnswers
import models.finalvalidation.*
import models.monthlyreturns.SelectedSubcontractor
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.*
import org.scalatestplus.mockito.MockitoSugar.mock
import pages.monthlyreturns.*
import pages.finalvalidations.*
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import play.api.libs.json.Json
import repositories.SessionRepository
import services.finalvalidation.FinalValidationDraftService
import uk.gov.hmrc.http.HeaderCarrier
import views.html.finalvalidations.ReviewSubcontractorDetailsView
import models.NormalMode

import java.util.UUID
import scala.concurrent.Future

class ReviewSubcontractorDetailsControllerSpec extends SpecBase {

  private val draftId = "draft-123"

  private val request =
    FakeRequest(
      GET,
      routes.ReviewSubcontractorDetailsController.onPageLoad().url
    )

  private val submitRequest =
    FakeRequest(
      POST,
      routes.ReviewSubcontractorDetailsController.onSubmit().url
    )

  private val userAnswers =
    emptyUserAnswers
      .setOrException(CisIdPage, "CIS-123")
      .setOrException(
        FinalValidationDraftIdPage,
        draftId
      )
      .setOrException(
        MonthlyFinalValidationSourcePage,
        MonthlyFinalValidationSource.SelectSubcontractors
      )

  private def draft(
    firstReadiness: String,
    secondReadiness: String
  ): FinalValidationDraft =
    Json
      .obj(
        "subcontractors" -> Json.arr(
          Json.obj(
            "subcontractorId"   -> 1L,
            "subbieResourceRef" -> 10L,
            "baseVersion"       -> 1,
            "subcontractorType" -> "soletrader",
            "displayName"       -> "First Subcontractor",
            "base"              -> Json.obj(
              "firstName" -> "First",
              "surname"   -> "Subcontractor"
            ),
            "proposed"          -> Json.obj(
              "firstName" -> "First",
              "surname"   -> "Subcontractor"
            ),
            "changedTargets"    -> Json.arr(),
            "issues"            -> Json.arr(),
            "readiness"         -> firstReadiness,
            "commitStatus"      -> "Pending"
          ),
          Json.obj(
            "subcontractorId"   -> 2L,
            "subbieResourceRef" -> 20L,
            "baseVersion"       -> 1,
            "subcontractorType" -> "soletrader",
            "displayName"       -> "Second Subcontractor",
            "base"              -> Json.obj(
              "firstName" -> "Second",
              "surname"   -> "Subcontractor"
            ),
            "proposed"          -> Json.obj(
              "firstName" -> "Second",
              "surname"   -> "Subcontractor"
            ),
            "changedTargets"    -> Json.arr(),
            "issues"            -> Json.arr(),
            "readiness"         -> secondReadiness,
            "commitStatus"      -> "Pending"
          )
        )
      )
      .as[FinalValidationDraft]

  "ReviewSubcontractorDetailsController.onPageLoad" - {

    "render subcontractors from the Final Validation draft" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Incomplete",
            secondReadiness = "Complete"
          )
        )
      )

      val application =
        applicationWith(
          userAnswers = userAnswers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, request).value

        val view =
          application.injector
            .instanceOf[ReviewSubcontractorDetailsView]

        status(result) mustBe OK

        contentAsString(result) mustBe
          view(
            ReviewSubcontractorDetailsPageModel(
              Seq(
                ReviewSubcontractorDetailsRow(
                  1L,
                  "First Subcontractor",
                  true
                ),
                ReviewSubcontractorDetailsRow(
                  2L,
                  "Second Subcontractor",
                  false
                )
              ),
              false,
              controllers.monthlyreturns.routes.SelectSubcontractorsController
                .onPageLoad(None)
                .url
            )
          )(
            request,
            messages(application)
          ).toString

        verify(finalValidationDraftService)
          .get(
            any[String],
            any[String]
          )(any[HeaderCarrier])
      }
    }

    "render WhichSubcontractorsToAdd Back URL for CheckMode" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answers =
        userAnswers.setOrException(
          MonthlyFinalValidationSourcePage,
          MonthlyFinalValidationSource.WhichSubcontractorsToAdd(CheckMode.toString)
        )

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Incomplete",
            secondReadiness = "Complete"
          )
        )
      )

      val application =
        applicationWith(
          userAnswers = answers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, request).value

        val view =
          application.injector
            .instanceOf[ReviewSubcontractorDetailsView]

        status(result) mustBe OK

        contentAsString(result) mustBe
          view(
            ReviewSubcontractorDetailsPageModel(
              Seq(
                ReviewSubcontractorDetailsRow(
                  1L,
                  "First Subcontractor",
                  true
                ),
                ReviewSubcontractorDetailsRow(
                  2L,
                  "Second Subcontractor",
                  false
                )
              ),
              false,
              controllers.amend.routes.WhichSubcontractorsToAddController
                .onPageLoad(CheckMode)
                .url
            )
          )(
            request,
            messages(application)
          ).toString
      }
    }

    "redirect to JourneyRecovery when there is no Final Validation draft id" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answersWithoutDraftId =
        userAnswers
          .remove(FinalValidationDraftIdPage)
          .get

      val application =
        applicationWith(
          userAnswers = answersWithoutDraftId,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, request).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.routes.JourneyRecoveryController
            .onPageLoad()
            .url
      }
    }
  }

  "ReviewSubcontractorDetailsController.onSubmit" - {

    "redirect back to review when the draft is incomplete" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Complete",
            secondReadiness = "Incomplete"
          )
        )
      )

      val application =
        applicationWith(
          userAnswers = userAnswers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, submitRequest).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          routes.ReviewSubcontractorDetailsController
            .onPageLoad()
            .url
      }
    }

    "commit and continue to SubcontractorDetailsAdded after Final Validation when verification is required" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answers =
        userAnswers.setOrException(
          FinalValidationVerificationRequiredPage,
          true
        )

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Complete",
            secondReadiness = "Complete"
          )
        )
      )

      when(
        finalValidationDraftService.commit(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(Future.unit)

      when(
        sessionRepository.set(any())
      ).thenReturn(Future.successful(true))

      val application =
        applicationWith(
          userAnswers = answers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, submitRequest).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(NormalMode)
            .url

        verify(finalValidationDraftService)
          .commit(
            any[String],
            any[String]
          )(any[HeaderCarrier])

        val userAnswersCaptor =
          ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(sessionRepository)
          .set(userAnswersCaptor.capture())

        userAnswersCaptor.getValue
          .get(FinalValidationDraftIdPage) mustBe None

        userAnswersCaptor.getValue
          .get(MonthlyFinalValidationSourcePage) mustBe None

        userAnswersCaptor.getValue
          .get(FinalValidationVerificationRequiredPage) mustBe Some(true)

        userAnswersCaptor.getValue
          .get(MonthlyFinalValidationContinuationPage) mustBe Some(NormalMode.toString)
      }
    }

    "commit and continue to SubcontractorDetailsAdded after Final Validation when verification is not required" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answers =
        userAnswers.setOrException(
          FinalValidationVerificationRequiredPage,
          false
        )

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Complete",
            secondReadiness = "Complete"
          )
        )
      )

      when(
        finalValidationDraftService.commit(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(Future.unit)

      when(
        sessionRepository.set(any())
      ).thenReturn(Future.successful(true))

      val application =
        applicationWith(
          userAnswers = answers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, submitRequest).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(NormalMode)
            .url

        verify(finalValidationDraftService)
          .commit(
            any[String],
            any[String]
          )(any[HeaderCarrier])

        verify(sessionRepository)
          .set(any())
      }
    }

    "commit and continue in CheckMode when source is WhichSubcontractorsToAdd" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answers =
        userAnswers.setOrException(
          MonthlyFinalValidationSourcePage,
          MonthlyFinalValidationSource.WhichSubcontractorsToAdd(CheckMode.toString)
        )

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Complete",
            secondReadiness = "Complete"
          )
        )
      )

      when(
        finalValidationDraftService.commit(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(Future.unit)

      when(
        sessionRepository.set(any())
      ).thenReturn(Future.successful(true))

      val application =
        applicationWith(
          userAnswers = answers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, submitRequest).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
            .onPageLoadAfterFinalValidation(CheckMode)
            .url

        verify(finalValidationDraftService)
          .commit(
            any[String],
            any[String]
          )(any[HeaderCarrier])

        val userAnswersCaptor =
          ArgumentCaptor.forClass(classOf[UserAnswers])

        verify(sessionRepository)
          .set(userAnswersCaptor.capture())

        userAnswersCaptor.getValue
          .get(FinalValidationDraftIdPage) mustBe None

        userAnswersCaptor.getValue
          .get(MonthlyFinalValidationSourcePage) mustBe None

        userAnswersCaptor.getValue
          .get(MonthlyFinalValidationContinuationPage) mustBe Some(CheckMode.toString)
      }
    }

    "redirect to JourneyRecovery when the source is missing" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answersWithoutSource =
        userAnswers
          .remove(MonthlyFinalValidationSourcePage)
          .get

      val application =
        applicationWith(
          userAnswers = answersWithoutSource,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository
        )

      running(application) {
        val result =
          route(application, submitRequest).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.routes.JourneyRecoveryController
            .onPageLoad()
            .url
      }
    }
  }

  // Multi-tab
  "ReviewSubcontractorDetailsController.onPageLoadWithId" - {

    "render subcontractors from the scoped Final Validation draft" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      when(
        finalValidationDraftService.get(
          any[String],
          any[String]
        )(any[HeaderCarrier])
      ).thenReturn(
        Future.successful(
          draft(
            firstReadiness = "Incomplete",
            secondReadiness = "Complete"
          )
        )
      )

      val application =
        applicationWith(
          userAnswers = scopedUserAnswers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository,
          multiTabEnabled = true
        )

      running(application) {
        val result =
          route(application, requestWithId).value

        val view =
          application.injector
            .instanceOf[ReviewSubcontractorDetailsView]

        status(result) mustBe OK

        contentAsString(result) mustBe
          view(
            ReviewSubcontractorDetailsPageModel(
              Seq(
                ReviewSubcontractorDetailsRow(
                  1L,
                  "First Subcontractor",
                  true
                ),
                ReviewSubcontractorDetailsRow(
                  2L,
                  "Second Subcontractor",
                  false
                )
              ),
              false,
              controllers.monthlyreturns.routes.SelectSubcontractorsController
                .onPageLoadWithId(flowId, None)
                .url
            ),
            Some(
              routes.ReviewSubcontractorDetailsController
                .onSubmitWithId(flowId)
            ),
            Some((subcontractorId: Long) =>
              routes.UpdateSubcontractorDetailsController
                .onPageLoadWithId(flowId, subcontractorId)
            )
          )(
            requestWithId,
            messages(application)
          ).toString

        val cisIdCaptor   = ArgumentCaptor.forClass(classOf[String])
        val draftIdCaptor = ArgumentCaptor.forClass(classOf[String])

        verify(finalValidationDraftService)
          .get(
            cisIdCaptor.capture(),
            draftIdCaptor.capture()
          )(any[HeaderCarrier])

        cisIdCaptor.getValue mustBe scopedCisId
        draftIdCaptor.getValue mustBe scopedDraftId
      }
    }

    "redirect to JourneyRecovery when there is no scoped Final Validation draft id" in {
      val finalValidationDraftService =
        mock[FinalValidationDraftService]

      val sessionRepository =
        mock[SessionRepository]

      val answersWithoutDraftId =
        scopedUserAnswers
          .remove(FinalValidationDraftIdPage(id))
          .get

      val application =
        applicationWith(
          userAnswers = answersWithoutDraftId,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository,
          multiTabEnabled = true
        )

      running(application) {
        val result =
          route(application, requestWithId).value

        status(result) mustBe SEE_OTHER

        redirectLocation(result).value mustBe
          controllers.routes.JourneyRecoveryController
            .onPageLoad()
            .url

        verifyNoInteractions(finalValidationDraftService)
      }
    }

    "ReviewSubcontractorDetailsController.onSubmitWithId" - {

      "commit scoped draft, update subcontractor names, clear Final Validation state and continue" in {
        val finalValidationDraftService = mock[FinalValidationDraftService]
        val sessionRepository           = mock[SessionRepository]

        val selectedSubcontractor = SelectedSubcontractor(
          1L,
          "Old Subcontractor Name",
          Some(BigDecimal(1000)),
          Some(BigDecimal(200)),
          Some(BigDecimal(200))
        )

        val answers = scopedUserAnswers.setOrException(
          SelectedSubcontractorForFlowPage(id, 1),
          selectedSubcontractor
        )

        when(finalValidationDraftService.get(any[String], any[String])(any[HeaderCarrier]))
          .thenReturn(Future.successful(draft("Complete", "Complete")))

        when(finalValidationDraftService.commit(any[String], any[String])(any[HeaderCarrier]))
          .thenReturn(Future.unit)

        when(sessionRepository.set(any()))
          .thenReturn(Future.successful(true))

        val application = applicationWith(
          userAnswers = answers,
          finalValidationDraftService = finalValidationDraftService,
          sessionRepository = sessionRepository,
          multiTabEnabled = true
        )

        running(application) {
          val result = route(application, submitRequestWithId).value

          status(result) mustBe SEE_OTHER

          redirectLocation(result).value mustBe
            controllers.monthlyreturns.routes.SubcontractorDetailsAddedController
              .onPageLoadAfterFinalValidationWithId(flowId, NormalMode)
              .url

          val cisIdCaptor   = ArgumentCaptor.forClass(classOf[String])
          val draftIdCaptor = ArgumentCaptor.forClass(classOf[String])

          verify(finalValidationDraftService)
            .commit(cisIdCaptor.capture(), draftIdCaptor.capture())(any[HeaderCarrier])

          cisIdCaptor.getValue mustBe scopedCisId
          draftIdCaptor.getValue mustBe scopedDraftId

          val userAnswersCaptor = ArgumentCaptor.forClass(classOf[UserAnswers])
          verify(sessionRepository).set(userAnswersCaptor.capture())

          val savedAnswers = userAnswersCaptor.getValue

          savedAnswers.get(SelectedSubcontractorForFlowPage(id, 1)) mustBe
            Some(selectedSubcontractor.copy(name = "First Subcontractor"))

          savedAnswers.get(FinalValidationDraftIdPage(id)) mustBe None
          savedAnswers.get(MonthlyFinalValidationSourcePage(id)) mustBe None
          savedAnswers.get(MonthlyFinalValidationContinuationPage(id)) mustBe Some(NormalMode.toString)

          savedAnswers.get(FinalValidationDraftIdPage) mustBe Some(draftId)
          savedAnswers.get(FinalValidationDraftIdPage(otherId)) mustBe Some(otherDraftId)
        }
      }
    }
  }

  // Multi-tab
  private val flowId        = UUID.fromString("11111111-1111-1111-1111-111111111111")
  private val otherFlowId   = UUID.fromString("22222222-2222-2222-2222-222222222222")
  private val id            = flowId.toString
  private val otherId       = otherFlowId.toString
  private val scopedCisId   = "CIS-456"
  private val scopedDraftId = "scoped-draft-123"
  private val otherDraftId  = "other-draft-123"

  private val requestWithId =
    FakeRequest(
      GET,
      routes.ReviewSubcontractorDetailsController.onPageLoadWithId(flowId).url
    )

  private val submitRequestWithId =
    FakeRequest(
      POST,
      routes.ReviewSubcontractorDetailsController.onSubmitWithId(flowId).url
    )

  private val scopedUserAnswers =
    userAnswers
      .setOrException(
        MonthlyFinalValidationSourcePage,
        MonthlyFinalValidationSource.WhichSubcontractorsToAdd(CheckMode.toString)
      )
      .setOrException(CisIdPage(id), scopedCisId)
      .setOrException(
        FinalValidationDraftIdPage(id),
        scopedDraftId
      )
      .setOrException(
        MonthlyFinalValidationSourcePage(id),
        MonthlyFinalValidationSource.SelectSubcontractors
      )
      .setOrException(CisIdPage(otherId), "CIS-789")
      .setOrException(
        FinalValidationDraftIdPage(otherId),
        otherDraftId
      )
      .setOrException(
        MonthlyFinalValidationSourcePage(otherId),
        MonthlyFinalValidationSource.SelectSubcontractors
      )

  private def applicationWith(
    userAnswers: UserAnswers,
    finalValidationDraftService: FinalValidationDraftService,
    sessionRepository: SessionRepository,
    multiTabEnabled: Boolean = false
  ) =
    applicationBuilder(
      userAnswers = Some(userAnswers),
      additionalBindings = Seq(
        bind[FinalValidationDraftService]
          .toInstance(finalValidationDraftService),
        bind[SessionRepository]
          .toInstance(sessionRepository)
      )
    )
      .configure("features.multi-tab-enabled" -> multiTabEnabled)
      .build()
}
