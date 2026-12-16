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
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import play.api.Application
import play.api.i18n.Messages
import play.api.test.FakeRequest
import play.twirl.api.HtmlFormat
import models.monthlyreturns.SelectedSubcontractor
import play.api.i18n.{Lang, MessagesImpl}
import viewmodels.checkAnswers.monthlyreturns.SummarySubcontractorPaymentsViewModel
import views.html.monthlyreturns.SummarySubcontractorPaymentsView

import scala.math.BigDecimal

class SummarySubcontractorPaymentsViewSpec extends SpecBase {

  "SummarySubcontractorPaymentsView" - {

    "must render the page with correct heading and button" in new Setup {
      val html: HtmlFormat.Appendable =
        view(viewModel(subcontractorCount, totalPayments, totalMaterialsCost, totalCisDeductions))
      val doc: Document               = Jsoup.parse(html.body)

      doc.title             must include(messages("monthlyreturns.summarySubcontractorPayments.title"))
      doc.select("h1").text must include(messages("monthlyreturns.summarySubcontractorPayments.heading"))
      doc.select("a").text  must include(messages("site.continue"))
    }

    "must render payment details and a singular payments heading for 1 subcontractor" in new Setup {
      val html: HtmlFormat.Appendable = view(
        viewModel(1, BigDecimal("100.00"), BigDecimal("40.00"), BigDecimal("30.00"), Seq(oneSubcontractor))
      )
      val doc: Document               = Jsoup.parse(html.body)

      doc.select("h2").text must include(messages("monthlyreturns.summarySubcontractorPayments.paymentDetails.heading"))
      doc.select("h2").text must include(
        messages("monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.single", 1)
      )
    }

    "must render a plural payments heading when more than 1 subcontractor is added" in new Setup {
      val html: HtmlFormat.Appendable =
        view(viewModel(subcontractorCount, totalPayments, totalMaterialsCost, totalCisDeductions, paymentRows))
      val doc: Document               = Jsoup.parse(html.body)

      doc.select("h2").text must include(
        messages("monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.multiple", subcontractorCount)
      )
    }

    "must render a plural payments heading when no subcontractors are added" in new Setup {
      val html: HtmlFormat.Appendable = view(viewModel(0, BigDecimal(0), BigDecimal(0), BigDecimal(0)))
      val doc: Document               = Jsoup.parse(html.body)

      doc.select("h2").text must include(
        messages("monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.multiple", 0)
      )
    }

    "must render a payments table for each subcontractor with amounts to 2 decimal places" in new Setup {
      val html: HtmlFormat.Appendable = view(
        viewModel(2, BigDecimal("400.50"), BigDecimal("40.00"), BigDecimal("30.10"), paymentRows)
      )
      val doc: Document               = Jsoup.parse(html.body)

      val tableHead = doc.select("table thead tr").text
      tableHead must include(messages("monthlyreturns.summarySubcontractorPayments.table.subcontractor"))
      tableHead must include(messages("monthlyreturns.summarySubcontractorPayments.table.verificationNumber"))
      tableHead must include(messages("monthlyreturns.summarySubcontractorPayments.table.paymentsMade"))
      tableHead must include(messages("monthlyreturns.summarySubcontractorPayments.table.costOfMaterials"))
      tableHead must include(messages("monthlyreturns.summarySubcontractorPayments.table.taxDeducted"))

      val tableRows = doc.select("table tbody tr")
      tableRows.size mustBe 2
      tableRows.get(0).text must include("Amy Ltd")
      tableRows.get(0).text must include("V0001")
      tableRows.get(0).text must include("£100.50")
      tableRows.get(0).text must include("£40.00")
      tableRows.get(0).text must include("£30.10")
      tableRows.get(1).text must include("Zed Ltd")
      tableRows.get(1).select("th, td").get(1).text mustBe ""
    }

    "must render a print link that opens the browser print dialog" in new Setup {
      val html: HtmlFormat.Appendable =
        view(viewModel(subcontractorCount, totalPayments, totalMaterialsCost, totalCisDeductions))
      val doc: Document               = Jsoup.parse(html.body)

      val printLink = doc.select("a#print-link")
      printLink.text mustBe messages("monthlyreturns.summarySubcontractorPayments.printThisPage")
      printLink.attr("href") mustBe "#"
      printLink.attr("data-module") mustBe "hmrc-print-link"
    }

    "must render the Welsh payments heading and table labels" in new Setup {
      val welshMessages: Messages     = MessagesImpl(Lang("cy"), app.injector.instanceOf[play.api.i18n.MessagesApi])
      val html: HtmlFormat.Appendable =
        view(viewModel(1, BigDecimal(100), BigDecimal(40), BigDecimal(30), Seq(oneSubcontractor)))(
          request,
          welshMessages
        )
      val doc: Document               = Jsoup.parse(html.body)

      doc.select("h2").text             must include(
        welshMessages("monthlyreturns.summarySubcontractorPayments.paymentDetails.heading")
      )
      doc.select("h2").text             must include(
        welshMessages("monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.single", 1)
      )
      doc.select("table thead tr").text must include(
        welshMessages("monthlyreturns.summarySubcontractorPayments.table.verificationNumber")
      )
      doc.select("a#print-link").text mustBe welshMessages("monthlyreturns.summarySubcontractorPayments.printThisPage")
    }

    "must render summary list with correct totals" in new Setup {
      val html: HtmlFormat.Appendable =
        view(viewModel(subcontractorCount, totalPayments, totalMaterialsCost, totalCisDeductions))
      val doc: Document               = Jsoup.parse(html.body)

      val summaryRows = doc.select(".govuk-summary-list__row")
      summaryRows.size mustBe 3

      val keys = summaryRows.select(".govuk-summary-list__key").eachText()
      keys.get(0) mustEqual messages("monthlyreturns.summarySubcontractorPayments.totalPayments.label")
      keys.get(1) mustEqual messages("monthlyreturns.summarySubcontractorPayments.totalMaterialsCost.label")
      keys.get(2) mustEqual messages("monthlyreturns.summarySubcontractorPayments.totalCisDeductions.label")

      val values = summaryRows.select(".govuk-summary-list__value").eachText()
      values.get(0) mustEqual "£3,600.00"
      values.get(1) mustEqual "£900.00"
      values.get(2) mustEqual "£540.00"
    }

    "must format currency values correctly" in new Setup {
      val html: HtmlFormat.Appendable = view(
        viewModel(
          subcontractorCount,
          BigDecimal(1234.56),
          BigDecimal(789.01),
          BigDecimal(234.56)
        )
      )
      val doc: Document               = Jsoup.parse(html.body)

      val values = doc.select(".govuk-summary-list__value").eachText()
      values.get(0) mustEqual "£1,234.56"
      values.get(1) mustEqual "£789.01"
      values.get(2) mustEqual "£234.56"
    }

    "must handle zero values correctly" in new Setup {
      val html: HtmlFormat.Appendable = view(viewModel(0, BigDecimal(0), BigDecimal(0), BigDecimal(0)))
      val doc: Document               = Jsoup.parse(html.body)

      val values = doc.select(".govuk-summary-list__value").eachText()
      values.get(0) mustEqual "£0.00"
      values.get(1) mustEqual "£0.00"
      values.get(2) mustEqual "£0.00"
    }
  }

  trait Setup {
    val app: Application                          = applicationBuilder().build()
    val view: SummarySubcontractorPaymentsView    = app.injector.instanceOf[SummarySubcontractorPaymentsView]
    implicit val request: play.api.mvc.Request[_] = FakeRequest()
    implicit val messages: Messages               = play.api.i18n.MessagesImpl(
      play.api.i18n.Lang.defaultLang,
      app.injector.instanceOf[play.api.i18n.MessagesApi]
    )

    val subcontractorCount = 4
    val totalPayments      = BigDecimal(3600)
    val totalMaterialsCost = BigDecimal(900)
    val totalCisDeductions = BigDecimal(540)
    val oneSubcontractor   = SelectedSubcontractor(
      id = 1L,
      name = "Test Individual 1",
      totalPaymentsMade = Some(BigDecimal("100.00")),
      costOfMaterials = Some(BigDecimal("40.00")),
      totalTaxDeducted = Some(BigDecimal("30.00")),
      verificationNumber = Some("V123")
    )
    val paymentRows        = Seq(
      SelectedSubcontractor(
        id = 2L,
        name = "Zed Ltd",
        totalPaymentsMade = Some(BigDecimal(300)),
        costOfMaterials = Some(BigDecimal(0)),
        totalTaxDeducted = Some(BigDecimal(0))
      ),
      SelectedSubcontractor(
        id = 1L,
        name = "Amy Ltd",
        totalPaymentsMade = Some(BigDecimal("100.5")),
        costOfMaterials = Some(BigDecimal(40)),
        totalTaxDeducted = Some(BigDecimal("30.1")),
        verificationNumber = Some("V0001")
      )
    )

    def viewModel(
      count: Int,
      payments: BigDecimal,
      materials: BigDecimal,
      deductions: BigDecimal,
      subcontractors: Seq[SelectedSubcontractor] = Nil
    ) =
      SummarySubcontractorPaymentsViewModel(count, payments, materials, deductions, subcontractors)
  }
}
