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

package utils

import base.SpecBase
import models.amend.AmendmentDetails
import models.finalvalidation.MonthlyFinalValidationSource
import models.ReturnType.{MonthlyAmendedNilReturn, MonthlyAmendedStandardReturn, MonthlyNilReturn, MonthlyStandardReturn}
import models.monthlyreturns.{Declaration, SelectedSubcontractor, SubmissionConfirmationCache}
import models.submission.SubmissionDetails
import models.validation.SubcontractorValidationField.EmailAddress
import models.validation.{FieldValidationFailure, SubcontractorValidationFailure}
import models.{ReturnType, UserAnswers}
import pages.amend.{AmendmentDetailsPage, WhichSubcontractorsToAddPage}
import pages.finalvalidations.*
import pages.monthlyreturns.*
import pages.submission.*
import pages.validation.SubcontractorValidationFailuresPage
import utils.UserAnswerUtils.*

import java.time.*

class UserAnswerUtilsSpec extends SpecBase {

  private val validationFailures =
    List(
      SubcontractorValidationFailure(
        subcontractorId = 1L,
        failedFields = List(
          FieldValidationFailure(
            field = EmailAddress,
            value = Some("invalid-email")
          )
        )
      )
    )

  "UserAnswerUtils.isJourneyComplete" - {

    "when ReturnType is MonthlyNilReturn" - {

      "returns true when all nil return pages are answered (email not requested)" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyNilReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, false)
          .get
          .set(DeclarationPage, Set(Declaration.Confirmed))
          .get

        ua.isJourneyComplete mustBe true
      }

      "returns true when all nil return pages are answered (email requested and provided)" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyNilReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, true)
          .get
          .set(EnterYourEmailAddressPage, "test@test.com")
          .get
          .set(DeclarationPage, Set(Declaration.Confirmed))
          .get

        ua.isJourneyComplete mustBe true
      }

      "returns false when a required page is missing" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyNilReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          // SubmitInactivityRequestPage missing
          .set(ConfirmationByEmailPage, false)
          .get
          .set(DeclarationPage, Set(Declaration.Confirmed))
          .get

        ua.isJourneyComplete mustBe false
      }

      "returns false when email is requested but not provided" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyNilReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, true)
          .get
          // EnterYourEmailAddressPage missing
          .set(DeclarationPage, Set(Declaration.Confirmed))
          .get

        ua.isJourneyComplete mustBe false
      }

      "returns false when email is not requested but an email address is still saved (url-hopping scenario)" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyNilReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, false)
          .get
          .set(EnterYourEmailAddressPage, "stale@test.com")
          .get
          .set(DeclarationPage, Set(Declaration.Confirmed))
          .get

        ua.isJourneyComplete mustBe false
      }
    }

    "when ReturnType is MonthlyStandardReturn" - {

      "returns true when all standard return pages are answered (email not requested)" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyStandardReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SelectedSubcontractorPage(0), completeSub(0))
          .get
          .set(AllSubcontractorDetailsAdded, true)
          .get
          .set(PaymentDetailsConfirmationPage, true)
          .get
          .set(EmploymentStatusDeclarationPage, true)
          .get
          .set(VerifiedStatusDeclarationPage, true)
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, false)
          .get

        ua.isJourneyComplete mustBe true
      }

      "returns true when all standard return pages are answered (email requested and provided)" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyStandardReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SelectedSubcontractorPage(0), completeSub(0))
          .get
          .set(AllSubcontractorDetailsAdded, true)
          .get
          .set(PaymentDetailsConfirmationPage, true)
          .get
          .set(EmploymentStatusDeclarationPage, true)
          .get
          .set(VerifiedStatusDeclarationPage, true)
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, true)
          .get
          .set(EnterYourEmailAddressPage, "test@test.com")
          .get

        ua.isJourneyComplete mustBe true
      }

      "returns false when a required page is missing" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyStandardReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SelectedSubcontractorPage(0), completeSub(0))
          .get
          // SubcontractorDetailsAddedPage missing
          .set(PaymentDetailsConfirmationPage, true)
          .get
          .set(EmploymentStatusDeclarationPage, true)
          .get
          .set(VerifiedStatusDeclarationPage, true)
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, false)
          .get

        ua.isJourneyComplete mustBe false
      }

      "returns false when not all subcontractors are complete" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyStandardReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SelectedSubcontractorPage(0), incompleteSub(0))
          .get
          .set(AllSubcontractorDetailsAdded, true)
          .get
          .set(PaymentDetailsConfirmationPage, true)
          .get
          .set(EmploymentStatusDeclarationPage, true)
          .get
          .set(VerifiedStatusDeclarationPage, true)
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, false)
          .get

        ua.isJourneyComplete mustBe false
      }

      "returns false when SubcontractorDetailsAddedPage is false" in {
        val ua = UserAnswers("id")
          .set(ReturnTypePage, MonthlyStandardReturn)
          .get
          .set(DateConfirmPaymentsPage, java.time.LocalDate.now())
          .get
          .set(SelectedSubcontractorPage(0), completeSub(0))
          .get
          .set(AllSubcontractorDetailsAdded, false)
          .get
          .set(PaymentDetailsConfirmationPage, true)
          .get
          .set(EmploymentStatusDeclarationPage, true)
          .get
          .set(VerifiedStatusDeclarationPage, true)
          .get
          .set(SubmitInactivityRequestPage, true)
          .get
          .set(ConfirmationByEmailPage, false)
          .get

        ua.isJourneyComplete mustBe false
      }
    }

    "when ReturnType is not set" - {

      "returns false" in {
        UserAnswers("id").isJourneyComplete mustBe false
      }
    }
  }

  "UserAnswerUtils.firstIncompleteSubcontractorIndex" - {

    "returns 1 when there are no subcontractors" in {
      UserAnswers("id").firstIncompleteSubcontractorIndex mustBe 1
    }

    "returns 1 when all subcontractors are complete" in {
      val ua = UserAnswers("id")
        .setOrException(SelectedSubcontractorPage(0), completeSub(0))
        .setOrException(SelectedSubcontractorPage(1), completeSub(1))

      ua.firstIncompleteSubcontractorIndex mustBe 1
    }

    "returns the index of the single incomplete subcontractor" in {
      val ua = UserAnswers("id")
        .setOrException(SelectedSubcontractorPage(3), incompleteSub(3))

      ua.firstIncompleteSubcontractorIndex mustBe 3
    }

    "returns the minimum index among multiple incomplete subcontractors" in {
      val ua = UserAnswers("id")
        .setOrException(SelectedSubcontractorPage(0), completeSub(0))
        .setOrException(SelectedSubcontractorPage(2), incompleteSub(2))
        .setOrException(SelectedSubcontractorPage(5), incompleteSub(5))

      ua.firstIncompleteSubcontractorIndex mustBe 2
    }
  }

  "UserAnswerUtils.clearMonthlyReturnJourney" - {

    "removes all monthly return journey pages from UserAnswers" in {
      val submissionId = "submission-123"
      val ua           = UserAnswers("id")
        .set(DateConfirmPaymentsPage, java.time.LocalDate.of(2025, 1, 1))
        .get
        .set(SubmitInactivityRequestPage, true)
        .get
        .set(ConfirmationByEmailPage, true)
        .get
        .set(EnterYourEmailAddressPage, "test@example.com")
        .get
        .set(ResubmissionIdPage, 1L)
        .get
        .set(NilReturnStatusPage, "STARTED")
        .get
        .set(DeclarationPage, Set(Declaration.Confirmed))
        .get
        .set(SelectedSubcontractorPage(1), completeSub(1))
        .get
        .set(VerifySubcontractorsPage, true)
        .get
        .set(AllSubcontractorDetailsAdded, true)
        .get
        .set(PaymentDetailsConfirmationPage, true)
        .get
        .set(EmploymentStatusDeclarationPage, true)
        .get
        .set(VerifiedStatusDeclarationPage, true)
        .get
        .set(SubcontractorValidationFailuresPage, validationFailures)
        .get
        .set(
          pages.amend.AmendmentDetailsPage,
          models.amend.AmendmentDetails("1", 2025, 1, "Test", MonthlyAmendedStandardReturn, None)
        )
        .get
        .set(WhichSubcontractorsToAddPage, Set("10"))
        .get
        .set(OriginalSubcontractorCountPage, 2)
        .get
        .set(FinalValidationDraftIdPage, "draft-123")
        .get
        .set(MonthlyFinalValidationContinuationPage, "NormalMode")
        .get
        .set(MonthlyFinalValidationSourcePage, MonthlyFinalValidationSource.SelectSubcontractors)
        .get
        .set(pages.monthlyreturns.IsResumedMonthlyReturnPage, true)
        .get
        .set(ConfirmEmailAddressPage, "test@example.com")
        .get
        .set(NilReturnStatusPage, "DRAFT")
        .get
        .set(
          SubmissionDetailsPage,
          SubmissionDetails(
            id = submissionId,
            status = "SUBMITTED",
            irMark = "ir-mark",
            submittedAt = LocalDateTime.of(2025, 1, 1, 12, 0)
          )
        )
        .get
        .set(
          SubmissionConfirmationCachePage,
          SubmissionConfirmationCache(
            periodEnd = "January 2025",
            contractorName = Some("Test Contractor Ltd"),
            email = "test@test.com",
            submittedTime = "12:00pm",
            submittedDate = "1 January 2025",
            submittedDateTimeIso = Some("2025-01-01T12:00:00Z")
          )
        )
        .get
        .set(PollUrlPage, "https://poll.example.com")
        .get
        .set(PollIntervalPage, 10)
        .get
        .set(CorrelationIdPage, "correlation-id")
        .get
        .set(LastMessageDatePage, Instant.parse("2025-01-01T12:00:00Z"))
        .get
        .set(SubmissionStatusTimedOutPage(submissionId), true)
        .get
        .set(SuccessEmailSentPage(submissionId), true)
        .get
        .set(SubmissionJourneyCompletedPage("2025-01"), true)
        .get
        .set(SubmissionCreatedPage("2025-01"), true)
        .flatMap(_.set(CreatedSubmissionIdPage("2025-01"), "sub-123"))
        .get

      val result = ua.clearMonthlyReturnJourney

      result.isSuccess mustBe true
      val cleared = result.get

      cleared.get(DateConfirmPaymentsPage) mustBe None
      cleared.get(SubmitInactivityRequestPage) mustBe None
      cleared.get(ConfirmationByEmailPage) mustBe None
      cleared.get(EnterYourEmailAddressPage) mustBe None
      cleared.get(ResubmissionIdPage) mustBe None
      cleared.get(NilReturnStatusPage) mustBe None
      cleared.get(DeclarationPage) mustBe None
      cleared.get(SelectedSubcontractorPage(1)) mustBe None
      cleared.get(VerifySubcontractorsPage) mustBe None
      cleared.get(AllSubcontractorDetailsAdded) mustBe None
      cleared.get(PaymentDetailsConfirmationPage) mustBe None
      cleared.get(EmploymentStatusDeclarationPage) mustBe None
      cleared.get(VerifiedStatusDeclarationPage) mustBe None
      cleared.get(SubcontractorValidationFailuresPage) mustBe None
      cleared.get(ConfirmEmailAddressPage) mustBe None
      cleared.get(NilReturnStatusPage) mustBe None
      cleared.get(pages.amend.AmendmentDetailsPage) mustBe None
      cleared.get(WhichSubcontractorsToAddPage) mustBe None
      cleared.get(OriginalSubcontractorCountPage) mustBe None
      cleared.get(FinalValidationDraftIdPage) mustBe None
      cleared.get(MonthlyFinalValidationContinuationPage) mustBe None
      cleared.get(MonthlyFinalValidationSourcePage) mustBe None
      cleared.get(pages.monthlyreturns.IsResumedMonthlyReturnPage) mustBe None

      cleared.get(SubmissionDetailsPage) mustBe None
      cleared.get(PollUrlPage) mustBe None
      cleared.get(PollIntervalPage) mustBe None
      cleared.get(CorrelationIdPage) mustBe None
      cleared.get(LastMessageDatePage) mustBe None
      cleared.get(SubmissionStatusTimedOutPage(submissionId)) mustBe None
      cleared.get(SuccessEmailSentPage(submissionId)) mustBe None
      cleared.get(SubmissionJourneyCompletedPage("2025-01")) mustBe None
      cleared.get(SubmissionCreatedPage("2025-01")) mustBe None
      cleared.get(CreatedSubmissionIdPage("2025-01")) mustBe None
      cleared.get(SubmissionConfirmationCachePage) mustBe None
    }

    "retains non-journey pages such as CisIdPage and ReturnTypePage" in {
      val ua = UserAnswers("id")
        .set(CisIdPage, "CIS-123")
        .get
        .set(ReturnTypePage, ReturnType.MonthlyStandardReturn)
        .get
        .set(DateConfirmPaymentsPage, java.time.LocalDate.of(2025, 1, 1))
        .get
        .set(VerifySubcontractorsPage, true)
        .get

      val result = ua.clearMonthlyReturnJourney

      result.isSuccess mustBe true
      val cleared = result.get

      cleared.get(CisIdPage) mustBe Some("CIS-123")
      cleared.get(ReturnTypePage) mustBe Some(ReturnType.MonthlyStandardReturn)
      cleared.get(DateConfirmPaymentsPage) mustBe None
      cleared.get(VerifySubcontractorsPage) mustBe None
    }

    "succeeds on empty UserAnswers" in {
      val result = UserAnswers("id").clearMonthlyReturnJourney
      result.isSuccess mustBe true
    }
  }

  "UserAnswerUtils.clearAmendedMonthlyStandardReturnJourney" - {

    "removes all monthly return journey pages from UserAnswers" in {
      val ua = UserAnswers("id")
        .set(EmploymentStatusDeclarationPage, true)
        .get
        .set(SelectedSubcontractorPage(1), completeSub(1))
        .get
        .set(VerifySubcontractorsPage, true)
        .get
        .set(AllSubcontractorDetailsAdded, true)
        .get
        .set(PaymentDetailsConfirmationPage, true)
        .get
        .set(VerifiedStatusDeclarationPage, true)
        .get
        .set(SubmitInactivityRequestPage, true)
        .get
        .set(WhichSubcontractorsToAddPage, Set("10"))
        .get
        .set(SubcontractorValidationFailuresPage, validationFailures)
        .get
        .set(FinalValidationDraftIdPage, "draft-456")
        .get
        .set(MonthlyFinalValidationContinuationPage, "CheckMode")
        .get
        .set(
          MonthlyFinalValidationSourcePage,
          MonthlyFinalValidationSource.WhichSubcontractorsToAdd("CheckMode")
        )
        .get
        .set(pages.monthlyreturns.IsResumedMonthlyReturnPage, true)
        .get
        .set(
          SubmissionConfirmationCachePage,
          SubmissionConfirmationCache(
            periodEnd = "January 2025",
            contractorName = Some("Test Contractor Ltd"),
            email = "test@test.com",
            submittedTime = "12:00pm",
            submittedDate = "1 January 2025",
            submittedDateTimeIso = Some("2025-01-01T12:00:00Z")
          )
        )
        .get

      val result = ua.clearAmendedMonthlyStandardReturnJourney

      result.isSuccess mustBe true
      val cleared = result.get

      cleared.get(EmploymentStatusDeclarationPage) mustBe None
      cleared.get(SelectedSubcontractorPage(1)) mustBe None
      cleared.get(VerifySubcontractorsPage) mustBe None
      cleared.get(AllSubcontractorDetailsAdded) mustBe None
      cleared.get(PaymentDetailsConfirmationPage) mustBe None
      cleared.get(VerifiedStatusDeclarationPage) mustBe None
      cleared.get(SubmitInactivityRequestPage) mustBe None
      cleared.get(WhichSubcontractorsToAddPage) mustBe None
      cleared.get(SubcontractorValidationFailuresPage) mustBe None
      cleared.get(SubmissionConfirmationCachePage) mustBe None
      cleared.get(FinalValidationDraftIdPage) mustBe None
      cleared.get(MonthlyFinalValidationContinuationPage) mustBe None
      cleared.get(MonthlyFinalValidationSourcePage) mustBe None
      cleared.get(pages.monthlyreturns.IsResumedMonthlyReturnPage) mustBe None
    }

    "retains non-journey pages such as CisIdPage and ReturnTypePage" in {
      val ua = UserAnswers("id")
        .set(CisIdPage, "CIS-123")
        .get
        .set(ReturnTypePage, ReturnType.MonthlyAmendedNilReturn)
        .get
        .set(EmploymentStatusDeclarationPage, true)
        .get
        .set(VerifySubcontractorsPage, true)
        .get

      val result = ua.clearAmendedMonthlyStandardReturnJourney

      result.isSuccess mustBe true
      val cleared = result.get

      cleared.get(CisIdPage) mustBe Some("CIS-123")
      cleared.get(ReturnTypePage) mustBe Some(ReturnType.MonthlyAmendedNilReturn)
      cleared.get(EmploymentStatusDeclarationPage) mustBe None
      cleared.get(VerifySubcontractorsPage) mustBe None
    }

    "succeeds on empty UserAnswers" in {
      val result = UserAnswers("id").clearAmendedMonthlyStandardReturnJourney
      result.isSuccess mustBe true
    }
  }

  "returns true when all ID-scoped nil return pages are answered (email not requested)" in {
    val id = "test-id"

    val ua = UserAnswers("id")
      .setOrException(ReturnTypePage(id), MonthlyNilReturn)
      .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
      .setOrException(SubmitInactivityRequestPage(id), true)
      .setOrException(ConfirmationByEmailPage(id), false)
      .setOrException(DeclarationPage(id), Set(Declaration.Confirmed))

    ua.isJourneyComplete(id) mustBe true
    ua.setOrException(ReturnTypePage(id), MonthlyAmendedNilReturn).isJourneyComplete(id) mustBe true
  }

  "returns true when email is requested and provided" in {
    val id = "test-id"

    val ua = UserAnswers("id")
      .setOrException(ReturnTypePage(id), MonthlyNilReturn)
      .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
      .setOrException(SubmitInactivityRequestPage(id), true)
      .setOrException(ConfirmationByEmailPage(id), true)
      .setOrException(DeclarationPage(id), Set(Declaration.Confirmed))

    ua.isJourneyComplete(id) mustBe false

    val withEmail = ua.setOrException(EnterYourEmailAddressPage(id), "test@test.com")

    withEmail.isJourneyComplete(id) mustBe true

    val withoutEmail = withEmail.setOrException(ConfirmationByEmailPage(id), false)

    withoutEmail.get(EnterYourEmailAddressPage(id)) mustBe None
    withoutEmail.isJourneyComplete(id) mustBe true
  }

  "returns false when required ID-scoped answers are missing" in {
    val id = "test-id"

    val ua = UserAnswers("id")
      .setOrException(ReturnTypePage(id), MonthlyNilReturn)
      .setOrException(DateConfirmPaymentsPage, java.time.LocalDate.of(2025, 1, 1))
      .setOrException(SubmitInactivityRequestPage(id), true)
      .setOrException(ConfirmationByEmailPage(id), false)

    ua.isJourneyComplete(id) mustBe false
    UserAnswers("id").isJourneyComplete(id) mustBe false
  }

  "uses answers from the correct ID-scoped journey" in {
    val ua = UserAnswers("id")
      .setOrException(ReturnTypePage("first-id"), MonthlyNilReturn)
      .setOrException(DateConfirmPaymentsPage("first-id"), java.time.LocalDate.of(2025, 1, 1))
      .setOrException(SubmitInactivityRequestPage("first-id"), true)
      .setOrException(ConfirmationByEmailPage("first-id"), false)
      .setOrException(DeclarationPage("first-id"), Set(Declaration.Confirmed))
      .setOrException(ReturnTypePage("second-id"), MonthlyNilReturn)
      .setOrException(ReturnTypePage, MonthlyNilReturn)
      .setOrException(DeclarationPage, Set(Declaration.Confirmed))

    ua.isJourneyComplete("first-id") mustBe true
    ua.isJourneyComplete("second-id") mustBe false
  }

  "UserAnswerUtils.isJourneyComplete with id for standard returns" - {

    "returns true when all ID-scoped standard return pages are answered (email not requested)" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), false)

      ua.isJourneyComplete(id) mustBe true
      ua.setOrException(ReturnTypePage(id), MonthlyAmendedStandardReturn).isJourneyComplete(id) mustBe true
    }

    "returns true when all ID-scoped standard return pages are answered (email requested and provided)" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), true)
        .setOrException(EnterYourEmailAddressPage(id), "test@test.com")

      ua.isJourneyComplete(id) mustBe true
    }

    "returns false when a required ID-scoped standard return page is missing" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        // EmploymentStatusDeclarationPage missing
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), false)

      ua.isJourneyComplete(id) mustBe false
    }

    "returns false when not all ID-scoped subcontractors are complete" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 2), incompleteSub(2))
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), false)

      ua.isJourneyComplete(id) mustBe false
    }

    "returns false when ID-scoped subcontractor details added is false" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded(id), false)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), false)

      ua.isJourneyComplete(id) mustBe false
    }

    "returns false when ID-scoped email is requested but not provided" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), true)

      ua.isJourneyComplete(id) mustBe false
    }

    "only checks subcontractors belonging to the correct ID-scoped journey" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(SelectedSubcontractorForFlowPage("other-id", 2), incompleteSub(2))
        .setOrException(SelectedSubcontractorPage(3), incompleteSub(3))
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), false)

      ua.isJourneyComplete(id) mustBe true
    }
  }

  "UserAnswerUtils.clearMonthlyReturnJourney with id" - {

    "removes ID-scoped nil return and submission pages" in {
      val id     = "test-id"
      val period = "2025-01"

      val ua = UserAnswers("id")
        .setOrException(CisIdPage(id), "CIS-123")
        .setOrException(ReturnTypePage(id), MonthlyNilReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(ConfirmationByEmailPage(id), false)
        .setOrException(DeclarationPage(id), Set(Declaration.Confirmed))
        .setOrException(ResubmissionIdPage(id), 123L)
        .setOrException(IsResumedMonthlyReturnPage(id), true)
        .setOrException(PollUrlPage(id), "https://poll.example.com")
        .setOrException(PollIntervalPage(id), 10)
        .setOrException(CorrelationIdPage(id), "correlation-id")
        .setOrException(SubmissionCreatedForFlowPage(id, period), true)
        .setOrException(CreatedSubmissionIdForFlowPage(id, period), "sub-123")
        .setOrException(SubmissionJourneyCompletedForFlowPage(id, period), true)

      val cleared = ua.clearMonthlyReturnJourney(id).get

      cleared.get(CisIdPage(id)) mustBe None
      cleared.get(ReturnTypePage(id)) mustBe None
      cleared.get(DateConfirmPaymentsPage(id)) mustBe None
      cleared.get(SubmitInactivityRequestPage(id)) mustBe None
      cleared.get(ConfirmationByEmailPage(id)) mustBe None
      cleared.get(DeclarationPage(id)) mustBe None
      cleared.get(ResubmissionIdPage(id)) mustBe None
      cleared.get(IsResumedMonthlyReturnPage(id)) mustBe None
      cleared.get(PollUrlPage(id)) mustBe None
      cleared.get(PollIntervalPage(id)) mustBe None
      cleared.get(CorrelationIdPage(id)) mustBe None
      cleared.get(SubmissionCreatedForFlowPage(id, period)) mustBe None
      cleared.get(CreatedSubmissionIdForFlowPage(id, period)) mustBe None
      cleared.get(SubmissionJourneyCompletedForFlowPage(id, period)) mustBe None
    }

    "retains legacy and other ID-scoped journey answers" in {
      val ua = UserAnswers("id")
        .setOrException(CisIdPage, "CIS-legacy")
        .setOrException(ReturnTypePage, MonthlyNilReturn)
        .setOrException(DateConfirmPaymentsPage, java.time.LocalDate.of(2025, 1, 1))
        .setOrException(CisIdPage("first-id"), "CIS-123")
        .setOrException(ReturnTypePage("first-id"), MonthlyNilReturn)
        .setOrException(DateConfirmPaymentsPage("first-id"), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(CisIdPage("second-id"), "CIS-456")
        .setOrException(ReturnTypePage("second-id"), MonthlyNilReturn)
        .setOrException(DateConfirmPaymentsPage("second-id"), java.time.LocalDate.of(2025, 2, 1))
        .setOrException(SubmissionCreatedPage("2025-01"), true)
        .setOrException(SubmissionCreatedForFlowPage("first-id", "2025-01"), true)
        .setOrException(SubmissionCreatedForFlowPage("second-id", "2025-02"), true)

      val cleared = ua.clearMonthlyReturnJourney("first-id").get

      cleared.get(CisIdPage("first-id")) mustBe None
      cleared.get(ReturnTypePage("first-id")) mustBe None
      cleared.get(DateConfirmPaymentsPage("first-id")) mustBe None
      cleared.get(SubmissionCreatedForFlowPage("first-id", "2025-01")) mustBe None

      cleared.get(CisIdPage("second-id")) mustBe Some("CIS-456")
      cleared.get(ReturnTypePage("second-id")) mustBe Some(MonthlyNilReturn)
      cleared.get(DateConfirmPaymentsPage("second-id")) mustBe Some(java.time.LocalDate.of(2025, 2, 1))
      cleared.get(SubmissionCreatedForFlowPage("second-id", "2025-02")) mustBe Some(true)

      cleared.get(CisIdPage) mustBe Some("CIS-legacy")
      cleared.get(ReturnTypePage) mustBe Some(MonthlyNilReturn)
      cleared.get(DateConfirmPaymentsPage) mustBe Some(java.time.LocalDate.of(2025, 1, 1))
      cleared.get(SubmissionCreatedPage("2025-01")) mustBe Some(true)
    }

    "succeeds on empty UserAnswers" in {
      val result = UserAnswers("id").clearMonthlyReturnJourney("test-id")

      result.isSuccess mustBe true
    }

    "removes ID-scoped standard return and final validation pages" in {
      val id = "test-id"

      val ua = UserAnswers("id")
        .setOrException(CisIdPage(id), "CIS-123")
        .setOrException(ReturnTypePage(id), MonthlyStandardReturn)
        .setOrException(DateConfirmPaymentsPage(id), java.time.LocalDate.of(2025, 1, 1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 2), incompleteSub(2))
        .setOrException(VerifySubcontractorsPage(id), true)
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubcontractorValidationFailuresPage(id), validationFailures)
        .setOrException(OriginalSubcontractorCountPage(id), 2)
        .setOrException(FinalValidationDraftIdPage(id), "draft-123")
        .setOrException(MonthlyFinalValidationContinuationPage(id), "NormalMode")
        .setOrException(MonthlyFinalValidationSourcePage(id), MonthlyFinalValidationSource.SelectSubcontractors)

      val cleared = ua.clearMonthlyReturnJourney(id).get

      cleared.get(CisIdPage(id)) mustBe None
      cleared.get(ReturnTypePage(id)) mustBe None
      cleared.get(DateConfirmPaymentsPage(id)) mustBe None
      cleared.get(SelectedSubcontractorPage.all(id)) mustBe None
      cleared.get(SelectedSubcontractorForFlowPage(id, 1)) mustBe None
      cleared.get(SelectedSubcontractorForFlowPage(id, 2)) mustBe None
      cleared.get(VerifySubcontractorsPage(id)) mustBe None
      cleared.get(AllSubcontractorDetailsAdded(id)) mustBe None
      cleared.get(PaymentDetailsConfirmationPage(id)) mustBe None
      cleared.get(EmploymentStatusDeclarationPage(id)) mustBe None
      cleared.get(VerifiedStatusDeclarationPage(id)) mustBe None
      cleared.get(SubcontractorValidationFailuresPage(id)) mustBe None
      cleared.get(OriginalSubcontractorCountPage(id)) mustBe None
      cleared.get(FinalValidationDraftIdPage(id)) mustBe None
      cleared.get(MonthlyFinalValidationContinuationPage(id)) mustBe None
      cleared.get(MonthlyFinalValidationSourcePage(id)) mustBe None
    }

    "retains legacy and other ID-scoped standard return answers" in {
      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage, MonthlyStandardReturn)
        .setOrException(SelectedSubcontractorPage(1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded, true)
        .setOrException(ReturnTypePage("first-id"), MonthlyStandardReturn)
        .setOrException(SelectedSubcontractorForFlowPage("first-id", 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded("first-id"), true)
        .setOrException(ReturnTypePage("second-id"), MonthlyStandardReturn)
        .setOrException(SelectedSubcontractorForFlowPage("second-id", 1), completeSub(1))
        .setOrException(AllSubcontractorDetailsAdded("second-id"), true)

      val cleared = ua.clearMonthlyReturnJourney("first-id").get

      cleared.get(ReturnTypePage("first-id")) mustBe None
      cleared.get(SelectedSubcontractorForFlowPage("first-id", 1)) mustBe None
      cleared.get(AllSubcontractorDetailsAdded("first-id")) mustBe None

      cleared.get(ReturnTypePage("second-id")) mustBe Some(MonthlyStandardReturn)
      cleared.get(SelectedSubcontractorForFlowPage("second-id", 1)) mustBe Some(completeSub(1))
      cleared.get(AllSubcontractorDetailsAdded("second-id")) mustBe Some(true)

      cleared.get(ReturnTypePage) mustBe Some(MonthlyStandardReturn)
      cleared.get(SelectedSubcontractorPage(1)) mustBe Some(completeSub(1))
      cleared.get(AllSubcontractorDetailsAdded) mustBe Some(true)
    }

    "removes ID-scoped amendment pages while preserving legacy and other journey answers" in {
      val id      = "first-id"
      val otherId = "second-id"

      val amendmentDetails = AmendmentDetails(
        instanceId = "CIS-123",
        taxYear = 2025,
        taxMonth = 1,
        contractorName = "Test Contractor",
        originalReturnType = MonthlyStandardReturn,
        acceptedTime = None
      )

      val ua = UserAnswers("id")
        .setOrException(AmendmentDetailsPage(id), amendmentDetails)
        .setOrException(WhichSubcontractorsToAddPage(id), Set("1"))
        .setOrException(OriginalSubcontractorCountPage(id), 1)
        .setOrException(AmendmentDetailsPage(otherId), amendmentDetails)
        .setOrException(WhichSubcontractorsToAddPage(otherId), Set("2"))
        .setOrException(OriginalSubcontractorCountPage(otherId), 2)
        .setOrException(AmendmentDetailsPage, amendmentDetails)
        .setOrException(WhichSubcontractorsToAddPage, Set("3"))
        .setOrException(OriginalSubcontractorCountPage, 3)

      val cleared = ua.clearMonthlyReturnJourney(id).get

      cleared.get(AmendmentDetailsPage(id)) mustBe None
      cleared.get(WhichSubcontractorsToAddPage(id)) mustBe None
      cleared.get(OriginalSubcontractorCountPage(id)) mustBe None

      cleared.get(AmendmentDetailsPage(otherId)) mustBe Some(amendmentDetails)
      cleared.get(WhichSubcontractorsToAddPage(otherId)) mustBe Some(Set("2"))
      cleared.get(OriginalSubcontractorCountPage(otherId)) mustBe Some(2)

      cleared.get(AmendmentDetailsPage) mustBe Some(amendmentDetails)
      cleared.get(WhichSubcontractorsToAddPage) mustBe Some(Set("3"))
      cleared.get(OriginalSubcontractorCountPage) mustBe Some(3)
    }
  }

  "UserAnswerUtils.clearAmendedMonthlyStandardReturnJourney with id" - {

    "must remove scoped amended standard return pages while retaining the amendment context" in {
      val id      = "first-id"
      val taxDate = LocalDate.of(2025, 1, 1)

      val amendmentDetails = AmendmentDetails(
        instanceId = "CIS-123",
        taxYear = 2025,
        taxMonth = 1,
        contractorName = "Test Contractor Ltd",
        originalReturnType = MonthlyAmendedStandardReturn,
        acceptedTime = None
      )

      val confirmationCache = SubmissionConfirmationCache(
        periodEnd = "January 2025",
        contractorName = Some("Test Contractor Ltd"),
        email = "test@test.com",
        submittedTime = "12:00pm",
        submittedDate = "1 January 2025",
        submittedDateTimeIso = Some("2025-01-01T12:00:00Z")
      )

      val ua = UserAnswers("id")
        .setOrException(CisIdPage(id), "CIS-123")
        .setOrException(ContractorNamePage(id), "Test Contractor Ltd")
        .setOrException(DateConfirmPaymentsPage(id), taxDate)
        .setOrException(ReturnTypePage(id), MonthlyAmendedNilReturn)
        .setOrException(AmendmentDetailsPage(id), amendmentDetails)
        .setOrException(OriginalSubcontractorCountPage(id), 2)
        .setOrException(ResubmissionIdPage(id), 1L)
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(1))
        .setOrException(SelectedSubcontractorForFlowPage(id, 2), completeSub(2))
        .setOrException(VerifySubcontractorsPage(id), true)
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(VerifiedStatusDeclarationPage(id), true)
        .setOrException(SubmitInactivityRequestPage(id), true)
        .setOrException(WhichSubcontractorsToAddPage(id), Set("1", "2"))
        .setOrException(SubcontractorValidationFailuresPage(id), validationFailures)
        .setOrException(SubmissionConfirmationCachePage(id), confirmationCache)
        .setOrException(FinalValidationDraftIdPage(id), "draft-456")
        .setOrException(MonthlyFinalValidationContinuationPage(id), "CheckMode")
        .setOrException(
          MonthlyFinalValidationSourcePage(id),
          MonthlyFinalValidationSource.WhichSubcontractorsToAdd("CheckMode")
        )
        .setOrException(IsResumedMonthlyReturnPage(id), true)

      val result = ua.clearAmendedMonthlyStandardReturnJourney(id)

      result.isSuccess mustBe true

      val cleared = result.get

      cleared.get(EmploymentStatusDeclarationPage(id)) mustBe None
      cleared.get(SelectedSubcontractorPage.all(id)) mustBe None
      cleared.get(SelectedSubcontractorForFlowPage(id, 1)) mustBe None
      cleared.get(SelectedSubcontractorForFlowPage(id, 2)) mustBe None
      cleared.get(VerifySubcontractorsPage(id)) mustBe None
      cleared.get(AllSubcontractorDetailsAdded(id)) mustBe None
      cleared.get(PaymentDetailsConfirmationPage(id)) mustBe None
      cleared.get(VerifiedStatusDeclarationPage(id)) mustBe None
      cleared.get(SubmitInactivityRequestPage(id)) mustBe None
      cleared.get(WhichSubcontractorsToAddPage(id)) mustBe None
      cleared.get(SubcontractorValidationFailuresPage(id)) mustBe None
      cleared.get(SubmissionConfirmationCachePage(id)) mustBe None
      cleared.get(FinalValidationDraftIdPage(id)) mustBe None
      cleared.get(MonthlyFinalValidationContinuationPage(id)) mustBe None
      cleared.get(MonthlyFinalValidationSourcePage(id)) mustBe None
      cleared.get(IsResumedMonthlyReturnPage(id)) mustBe None

      cleared.get(CisIdPage(id)) mustBe Some("CIS-123")
      cleared.get(ContractorNamePage(id)) mustBe Some("Test Contractor Ltd")
      cleared.get(DateConfirmPaymentsPage(id)) mustBe Some(taxDate)
      cleared.get(ReturnTypePage(id)) mustBe Some(MonthlyAmendedNilReturn)
      cleared.get(AmendmentDetailsPage(id)) mustBe Some(amendmentDetails)
      cleared.get(OriginalSubcontractorCountPage(id)) mustBe Some(2)
      cleared.get(ResubmissionIdPage(id)) mustBe Some(1L)
    }

    "must retain legacy and other ID-scoped amended standard return answers" in {
      val id      = "first-id"
      val otherId = "second-id"

      val ua = UserAnswers("id")
        .setOrException(ReturnTypePage, MonthlyAmendedStandardReturn)
        .setOrException(SelectedSubcontractorPage(1), completeSub(1))
        .setOrException(EmploymentStatusDeclarationPage, true)
        .setOrException(AllSubcontractorDetailsAdded, true)
        .setOrException(PaymentDetailsConfirmationPage, true)
        .setOrException(WhichSubcontractorsToAddPage, Set("1"))
        .setOrException(FinalValidationDraftIdPage, "legacy-draft")
        .setOrException(MonthlyFinalValidationContinuationPage, "NormalMode")
        .setOrException(ReturnTypePage(id), MonthlyAmendedStandardReturn)
        .setOrException(SelectedSubcontractorForFlowPage(id, 1), completeSub(2))
        .setOrException(EmploymentStatusDeclarationPage(id), true)
        .setOrException(AllSubcontractorDetailsAdded(id), true)
        .setOrException(PaymentDetailsConfirmationPage(id), true)
        .setOrException(WhichSubcontractorsToAddPage(id), Set("2"))
        .setOrException(FinalValidationDraftIdPage(id), "first-draft")
        .setOrException(MonthlyFinalValidationContinuationPage(id), "NormalMode")
        .setOrException(ReturnTypePage(otherId), MonthlyAmendedStandardReturn)
        .setOrException(SelectedSubcontractorForFlowPage(otherId, 1), completeSub(3))
        .setOrException(EmploymentStatusDeclarationPage(otherId), true)
        .setOrException(AllSubcontractorDetailsAdded(otherId), true)
        .setOrException(PaymentDetailsConfirmationPage(otherId), true)
        .setOrException(WhichSubcontractorsToAddPage(otherId), Set("3"))
        .setOrException(FinalValidationDraftIdPage(otherId), "second-draft")
        .setOrException(MonthlyFinalValidationContinuationPage(otherId), "CheckMode")

      val cleared = ua.clearAmendedMonthlyStandardReturnJourney(id).get

      cleared.get(SelectedSubcontractorPage.all(id)) mustBe None
      cleared.get(EmploymentStatusDeclarationPage(id)) mustBe None
      cleared.get(AllSubcontractorDetailsAdded(id)) mustBe None
      cleared.get(PaymentDetailsConfirmationPage(id)) mustBe None
      cleared.get(WhichSubcontractorsToAddPage(id)) mustBe None
      cleared.get(FinalValidationDraftIdPage(id)) mustBe None
      cleared.get(MonthlyFinalValidationContinuationPage(id)) mustBe None
      cleared.get(ReturnTypePage(id)) mustBe Some(MonthlyAmendedStandardReturn)

      cleared.get(ReturnTypePage(otherId)) mustBe Some(MonthlyAmendedStandardReturn)
      cleared.get(SelectedSubcontractorForFlowPage(otherId, 1)) mustBe Some(completeSub(3))
      cleared.get(EmploymentStatusDeclarationPage(otherId)) mustBe Some(true)
      cleared.get(AllSubcontractorDetailsAdded(otherId)) mustBe Some(true)
      cleared.get(PaymentDetailsConfirmationPage(otherId)) mustBe Some(true)
      cleared.get(WhichSubcontractorsToAddPage(otherId)) mustBe Some(Set("3"))
      cleared.get(FinalValidationDraftIdPage(otherId)) mustBe Some("second-draft")
      cleared.get(MonthlyFinalValidationContinuationPage(otherId)) mustBe Some("CheckMode")

      cleared.get(ReturnTypePage) mustBe Some(MonthlyAmendedStandardReturn)
      cleared.get(SelectedSubcontractorPage(1)) mustBe Some(completeSub(1))
      cleared.get(EmploymentStatusDeclarationPage) mustBe Some(true)
      cleared.get(AllSubcontractorDetailsAdded) mustBe Some(true)
      cleared.get(PaymentDetailsConfirmationPage) mustBe Some(true)
      cleared.get(WhichSubcontractorsToAddPage) mustBe Some(Set("1"))
      cleared.get(FinalValidationDraftIdPage) mustBe Some("legacy-draft")
      cleared.get(MonthlyFinalValidationContinuationPage) mustBe Some("NormalMode")
    }

    "must succeed when clearing an empty ID-scoped journey" in {
      val ua = UserAnswers("id")

      val result = ua.clearAmendedMonthlyStandardReturnJourney("test-id")

      result.isSuccess mustBe true
      result.get.data mustBe ua.data
    }
  }

  private def completeSub(index: Int) = SelectedSubcontractor(
    id = index.toLong,
    name = s"Sub $index",
    totalPaymentsMade = Some(100),
    costOfMaterials = Some(50),
    totalTaxDeducted = Some(20)
  )

  private def incompleteSub(index: Int) = SelectedSubcontractor(
    id = index.toLong,
    name = s"Sub $index",
    totalPaymentsMade = None,
    costOfMaterials = None,
    totalTaxDeducted = None
  )
}
