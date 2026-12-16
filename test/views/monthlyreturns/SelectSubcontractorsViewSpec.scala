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

package views.monthlyreturns

import base.SpecBase
import forms.monthlyreturns.SelectSubcontractorsFormProvider
import models.monthlyreturns.SelectSubcontractorsFormData
import org.jsoup.Jsoup
import play.api.Application
import play.api.data.Form
import play.api.i18n.Messages
import play.api.test.FakeRequest
import viewmodels.SelectSubcontractorsViewModel
import views.html.monthlyreturns.SelectSubcontractorsView

class SelectSubcontractorsViewSpec extends SpecBase {

  "SelectSubcontractorsView" - {
    "must render the correct page title and heading" in new Setup {
      val html = view(form, subcontractors, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      doc.title must include(messages("monthlyreturns.selectSubcontractors.title"))
      doc.select("h1").text mustBe messages("monthlyreturns.selectSubcontractors.heading")
    }

    "must render the correct links for add subcontractor, select all and deselect all" in new Setup {
      val html       = view(form, subcontractors, updateYourListUrl)
      val doc        = Jsoup.parse(html.body)
      val linkText   = doc.getElementsByClass("govuk-link").eachText()
      val visible    = doc.select("a.govuk-link span[aria-hidden=true]").eachText()
      val hiddenText = doc.select("a.govuk-link span.govuk-visually-hidden").eachText()

      linkText   must contain(messages("monthlyreturns.selectSubcontractors.p2.link"))
      visible    must contain(messages("monthlyreturns.selectSubcontractors.selectAll.link"))
      visible    must contain(messages("monthlyreturns.selectSubcontractors.deselectAll.link"))
      hiddenText must contain(messages("monthlyreturns.selectSubcontractors.selectAll.link.hidden"))
      hiddenText must contain(messages("monthlyreturns.selectSubcontractors.deselectAll.link.hidden"))
    }

    "must render update your list link with correct URL" in new Setup {
      val html = view(form, subcontractors, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      val updateListLink =
        doc.select(s"a:contains(${messages("monthlyreturns.selectSubcontractors.p2.link")})")
      updateListLink.attr("href") mustBe updateYourListUrl
    }

    "must render select all link with correct URL" in new Setup {
      val html = view(form, subcontractors, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      val selectAllLink = doc.select(s"a:contains(${messages("monthlyreturns.selectSubcontractors.selectAll.link")})")
      selectAllLink
        .attr("href") mustBe controllers.monthlyreturns.routes.SelectSubcontractorsController.onPageLoad(Some(true)).url
    }

    "must render a unique accessible label for each subcontractor checkbox" in new Setup {
      val html = view(form, subcontractors, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      subcontractors.zipWithIndex.foreach { case (subcontractor, index) =>
        val checkbox = doc.select(s"#subcontractor-${subcontractor.id}")

        checkbox.size mustBe 1

        val label = doc.select(s"""label[for="subcontractor-${subcontractor.id}"]""")

        label.text() mustBe messages(
          "monthlyreturns.selectSubcontractors.includeThisMonth.accessibleLabel",
          index + 1,
          subcontractor.name
        )
      }
    }

    "must render deselect all link with correct URL" in new Setup {
      val html = view(form, subcontractors, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      val deselectAllLink =
        doc.select(s"a:contains(${messages("monthlyreturns.selectSubcontractors.deselectAll.link")})")
      deselectAllLink.attr("href") mustBe controllers.monthlyreturns.routes.SelectSubcontractorsController
        .onPageLoad(Some(false))
        .url
    }

    "must render the table headers in the correct order" in new Setup {
      val html    = view(form, subcontractors, updateYourListUrl)
      val doc     = Jsoup.parse(html.body)
      val headers = doc.select("table thead th").eachText()

      headers must contain theSameElementsInOrderAs Seq(
        messages("monthlyreturns.selectSubcontractors.table.th.includeThisMonth"),
        messages("monthlyreturns.selectSubcontractors.table.th.name"),
        messages("monthlyreturns.selectSubcontractors.table.th.verificationRequired"),
        messages("monthlyreturns.selectSubcontractors.table.th.verificationNumber"),
        messages("monthlyreturns.selectSubcontractors.table.th.taxTreatment")
      )
    }

    "must render the correct number of subcontractor rows in the table" in new Setup {
      val html = view(form, subcontractors, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      val rows = doc.select("table tbody tr")
      rows.size mustBe subcontractors.size
    }

    "must render empty subcontractor list with message" in new Setup {
      val html = view(form, Nil, updateYourListUrl)
      val doc  = Jsoup.parse(html.body)

      val rows = doc.select("table tbody tr")
      rows.size mustBe 1

      val td = rows.select("td")
      td.text() mustBe messages("monthlyreturns.selectSubcontractors.noSubcontractors")
    }
  }

  trait Setup {
    val app: Application                               = applicationBuilder().build()
    val view: SelectSubcontractorsView                 = app.injector.instanceOf[SelectSubcontractorsView]
    val formProvider: SelectSubcontractorsFormProvider = app.injector.instanceOf[SelectSubcontractorsFormProvider]
    val form: Form[SelectSubcontractorsFormData]       = formProvider()
    val updateYourListUrl: String                      =
      "http://localhost:6996/construction-industry-scheme/management/subcontractors/retrieve"
    implicit val request: play.api.mvc.Request[_]      = FakeRequest()
    implicit val messages: Messages                    = play.api.i18n.MessagesImpl(
      play.api.i18n.Lang.defaultLang,
      app.injector.instanceOf[play.api.i18n.MessagesApi]
    )

    val subcontractors = Seq(
      SelectSubcontractorsViewModel(1, "Alice, A", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(2, "Bob, B", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(3, "Charles, C", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(4, "Dave, D", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(5, "Elise, E", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(6, "Frank, F", true, Some("Unknown"), Some("Unknown"))
    )
  }

  trait SetupWithUpfrontDeclaration {
    val app: Application                               = applicationBuilder()
      .configure("features.select-subcontractors-upfront-declaration" -> true)
      .build()
    val view: SelectSubcontractorsView                 = app.injector.instanceOf[SelectSubcontractorsView]
    val formProvider: SelectSubcontractorsFormProvider = app.injector.instanceOf[SelectSubcontractorsFormProvider]
    val form: Form[SelectSubcontractorsFormData]       = formProvider()
    val updateYourListUrl: String                      =
      "http://localhost:6996/construction-industry-scheme/management/subcontractors/retrieve"
    implicit val request: play.api.mvc.Request[_]      = FakeRequest()
    implicit val messages: Messages                    = play.api.i18n.MessagesImpl(
      play.api.i18n.Lang.defaultLang,
      app.injector.instanceOf[play.api.i18n.MessagesApi]
    )

    val subcontractors = Seq(
      SelectSubcontractorsViewModel(1, "Alice, A", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(2, "Bob, B", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(3, "Charles, C", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(4, "Dave, D", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(5, "Elise, E", true, Some("Unknown"), Some("Unknown")),
      SelectSubcontractorsViewModel(6, "Frank, F", true, Some("Unknown"), Some("Unknown"))
    )
  }
}
