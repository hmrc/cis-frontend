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

package views.monthlyreturns

import base.SpecBase
import models.ReturnType
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import play.api.Application
import play.api.i18n.Messages
import play.api.test.FakeRequest
import play.twirl.api.HtmlFormat
import viewmodels.checkAnswers.monthlyreturns.SubmissionSuccessViewModel
import views.html.monthlyreturns.SubmissionSuccessView

class SubmissionSuccessViewSpec extends SpecBase {

  "SubmissionSuccessView" - {

    "must omit the contractor name row and render no stray text when contractor name is missing" in new Setup {

      val doc: Document = Jsoup.parse(view(vm.copy(contractorName = None)).toString)

      doc.select(".govuk-summary-list__key").eachText.toString must not include messages(
        "monthlyreturns.submissionSuccessful.contractorName"
      )
      doc.select(".govuk-summary-list__row").size mustBe 3
      doc.select(".govuk-summary-list").first.parent.ownText   must not include ")"
    }

    "must render the contractor name row when contractor name is present" in new Setup {

      val doc: Document = Jsoup.parse(html.toString)

      doc.select(".govuk-summary-list__row").size mustBe 4
      doc.select(".govuk-summary-list__value").first.text mustBe contractorName
    }

    "must render the page when email is provided" in new Setup {

      val doc: Document = Jsoup.parse(html.toString)

      doc.title must include(messages("monthlyreturns.submissionSuccess.title", returnTypeMessage))

      val recruitmentBanner = doc.select(".hmrc-user-research-banner")

      recruitmentBanner.isEmpty mustBe false
      recruitmentBanner.select("a").attr("href") must include(
        app.injector.instanceOf[config.FrontendAppConfig].userResearchUrl
      )

      doc.select(".govuk-panel__title").text must include(
        messages("monthlyreturns.submissionSuccess.heading", returnTypeMessage)
      )

      doc.select(".govuk-panel__body").text must include(reference)

      doc.select("p.govuk-body").text must include(
        messages(
          "monthlyreturns.submissionSuccessful.submitted.line",
          submittedTime,
          submittedDate
        )
      )

      doc.select("h2").text must include(
        messages("monthlyreturns.submissionSuccessful.submissionDetails.heading")
      )

      val summaryText: String = doc.select(".govuk-summary-list").text()

      summaryText must include(contractorName)
      summaryText must include(empRef)
      summaryText must include(messages(s"monthlyreturns.returnType.${submissionType.toString}"))
      summaryText must include(periodEnd)

      doc.select("p.govuk-body").text must include(
        messages(
          "monthlyreturns.submissionSuccessful.confirmationOfSuccessfulSubmission",
          email
        )
      )

      doc.select("a.govuk-link").text must include(
        messages("monthlyreturns.submissionSuccessful.submissionHistory.link")
      )

      doc
        .select(s"a:contains(${messages("monthlyreturns.submissionSuccessful.submissionHistory.link")})")
        .attr("href") mustBe app.injector.instanceOf[config.FrontendAppConfig].submissionHistoryUrlFor(cisId)

      doc.select(".govuk-inset-text").text must include(
        messages("monthlyreturns.submissionSuccessful.inset")
      )

      doc.select("a.govuk-link").text must include(
        messages("monthlyreturns.submissionSuccessful.print")
      )

      doc.select("a.govuk-link").text must include(
        messages("monthlyreturns.submissionSuccessful.backToManageYourCISReturn.link")
      )

      doc.select("a.govuk-link").text must include(
        messages("monthlyreturns.submissionSuccessful.questionsAboutReturnSubmission.link")
      )

      doc.select("h2").text must include(
        messages("monthlyreturns.submissionSuccessful.feedback.heading")
      )

      doc.select("p.govuk-body").text must include(
        messages("monthlyreturns.submissionSuccessful.feedback.p1")
      )

      doc.select("a.govuk-link").text must include(
        messages("monthlyreturns.submissionSuccessful.feedback.p2.link")
      )

      doc
        .select(s"a[href='${app.injector.instanceOf[config.FrontendAppConfig].cisFeedbackSurveyUrl}']")
        .text must include(messages("monthlyreturns.submissionSuccessful.feedback.p2.link"))

      doc.select("h2").text must not include
        messages("monthlyreturns.submissionSuccessful.whatHappensNext.h2")

      doc.select("a.govuk-link").text must include(
        messages("monthlyreturns.submissionSuccessful.backToManageYourCISReturn.link")
      )
    }

    "must not render the recruitment banner when user research banner flag is disabled" in new SetupWithBannerDisabled {

      val doc: Document = Jsoup.parse(html.toString)

      doc.select(".hmrc-user-research-banner").isEmpty mustBe true
    }

    "must render the page when email is empty" in new Setup {

      override def email: String = ""

      val doc: Document = Jsoup.parse(html.toString)

      doc.title must include(messages("monthlyreturns.submissionSuccess.title", returnTypeMessage))

      doc.select(".govuk-panel__title").text must include(
        messages("monthlyreturns.submissionSuccess.heading", returnTypeMessage)
      )

      doc.select(".govuk-panel__body").text must include(reference)

      doc.select("p.govuk-body").text must include(
        messages(
          "monthlyreturns.submissionSuccessful.submitted.line",
          submittedTime,
          submittedDate
        )
      )

      doc.select("h2").text must include(
        messages("monthlyreturns.submissionSuccessful.submissionDetails.heading")
      )

      val summaryText: String = doc.select(".govuk-summary-list").text()

      summaryText must include(contractorName)
      summaryText must include(empRef)
      summaryText must include(messages(s"monthlyreturns.returnType.${submissionType.toString}"))
      summaryText must include(periodEnd)

      doc.select("p.govuk-body").text must not include
        messages("monthlyreturns.submissionSuccessful.confirmationOfSuccessfulSubmission", email)

      doc.select("h2").text must include(
        messages("monthlyreturns.submissionSuccessful.whatHappensNext.h2")
      )

      doc.select("p.govuk-body").text must include(
        messages("monthlyreturns.submissionSuccessful.whatHappensNext.p")
      )
    }
  }

  trait Setup {

    def email: String = "test@test.com"

    val app: Application            = applicationBuilder().build()
    val view: SubmissionSuccessView = app.injector.instanceOf[SubmissionSuccessView]

    implicit val request: play.api.mvc.Request[_] = FakeRequest()

    implicit val messages: Messages =
      play.api.i18n.MessagesImpl(
        play.api.i18n.Lang.defaultLang,
        app.injector.instanceOf[play.api.i18n.MessagesApi]
      )

    val reference                  = "ABC1234567890123456789"
    val periodEnd                  = "February 2026"
    val submittedTime              = "10:30am"
    val submittedDate              = "6 Jan 2026"
    val contractorName             = "Test Contractor Ltd"
    val empRef                     = "123/AB456"
    val submissionType: ReturnType = ReturnType.MonthlyNilReturn
    val cisId                      = "1"
    val returnTypeMessage: String  = messages(s"monthlyreturns.returnType.${submissionType.toString}")

    lazy val vm: SubmissionSuccessViewModel = SubmissionSuccessViewModel(
      reference = reference,
      periodEnd = periodEnd,
      submittedTime = submittedTime,
      submittedDate = submittedDate,
      contractorName = Some(contractorName),
      empRef = empRef,
      email = email,
      submissionType = submissionType,
      cisId = cisId
    )

    lazy val html: HtmlFormat.Appendable = view(vm)
  }

  trait SetupWithBannerDisabled {
    val app: Application            =
      applicationBuilder()
        .configure("features.user-research-banner-enabled" -> false)
        .build()
    val view: SubmissionSuccessView = app.injector.instanceOf[SubmissionSuccessView]

    implicit val request: play.api.mvc.Request[_] = FakeRequest()
    implicit val messages: Messages               =
      play.api.i18n.MessagesImpl(
        play.api.i18n.Lang.defaultLang,
        app.injector.instanceOf[play.api.i18n.MessagesApi]
      )

    lazy val vm: SubmissionSuccessViewModel = SubmissionSuccessViewModel(
      reference = "ABC1234567890123456789",
      periodEnd = "February 2026",
      submittedTime = "10:30am",
      submittedDate = "6 Jan 2026",
      contractorName = Some("Test Contractor Ltd"),
      empRef = "123/AB456",
      email = "test@test.com",
      submissionType = ReturnType.MonthlyNilReturn,
      cisId = "1"
    )

    lazy val html: HtmlFormat.Appendable = view(vm)
  }
}
