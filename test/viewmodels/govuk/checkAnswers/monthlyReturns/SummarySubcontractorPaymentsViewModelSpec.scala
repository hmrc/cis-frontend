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

package viewmodels.checkAnswers.monthlyreturns

import models.monthlyreturns.SelectedSubcontractor
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import play.api.i18n.Messages
import play.api.test.Helpers

class SummarySubcontractorPaymentsViewModelSpec extends AnyFreeSpec with Matchers {

  private implicit val messages: Messages = Helpers.stubMessages()

  "SummarySubcontractorPaymentsViewModel" - {

    "must produce exactly 3 rows" in {
      val vm = SummarySubcontractorPaymentsViewModel(4, BigDecimal(3600), BigDecimal(900), BigDecimal(540))
      vm.rows.size mustBe 3
    }

    "must set subcontractorCount correctly" in {
      val vm = SummarySubcontractorPaymentsViewModel(4, BigDecimal(3600), BigDecimal(900), BigDecimal(540))
      vm.subcontractorCount mustBe 4
    }

    "must format totalPayments with currency symbol in the first row value" in {
      val vm = SummarySubcontractorPaymentsViewModel(1, BigDecimal(500), BigDecimal(0), BigDecimal(0))
      vm.rows.head.value.content.asHtml.toString must include("£500")
    }

    "must format totalMaterialsCost with currency symbol in the second row value" in {
      val vm = SummarySubcontractorPaymentsViewModel(1, BigDecimal(0), BigDecimal(200.50), BigDecimal(0))
      vm.rows(1).value.content.asHtml.toString must include("£200.50")
    }

    "must format totalCisDeductions with currency symbol in the third row value" in {
      val vm = SummarySubcontractorPaymentsViewModel(1, BigDecimal(0), BigDecimal(0), BigDecimal(540))
      vm.rows(2).value.content.asHtml.toString must include("£540")
    }

    "must use the correct message keys for row labels" in {
      val vm = SummarySubcontractorPaymentsViewModel(1, BigDecimal(100), BigDecimal(200), BigDecimal(300))

      vm.rows.head.key.content.asHtml.toString must include(
        "monthlyreturns.summarySubcontractorPayments.totalPayments.label"
      )
      vm.rows(1).key.content.asHtml.toString   must include(
        "monthlyreturns.summarySubcontractorPayments.totalMaterialsCost.label"
      )
      vm.rows(2).key.content.asHtml.toString   must include(
        "monthlyreturns.summarySubcontractorPayments.totalCisDeductions.label"
      )
    }

    "must produce no action links on any row" in {
      val vm = SummarySubcontractorPaymentsViewModel(2, BigDecimal(500), BigDecimal(100), BigDecimal(80))
      vm.rows.foreach(row => row.actions mustBe None)
    }

    "must handle zero values" in {
      val vm = SummarySubcontractorPaymentsViewModel(0, BigDecimal(0), BigDecimal(0), BigDecimal(0))
      vm.rows.head.value.content.asHtml.toString must include("£0")
      vm.rows(1).value.content.asHtml.toString   must include("£0")
      vm.rows(2).value.content.asHtml.toString   must include("£0")
    }

    "must format decimal values correctly" in {
      val vm = SummarySubcontractorPaymentsViewModel(1, BigDecimal(999.99), BigDecimal(500.50), BigDecimal(100.25))
      vm.rows.head.value.content.asHtml.toString must include("£999.99")
      vm.rows(1).value.content.asHtml.toString   must include("£500.50")
      vm.rows(2).value.content.asHtml.toString   must include("£100.25")
    }

    "must use the singular payments heading when there is 1 subcontractor" in {
      val vm = SummarySubcontractorPaymentsViewModel(1, BigDecimal(100), BigDecimal(0), BigDecimal(0))
      vm.paymentsHeadingKey mustBe "monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.single"
    }

    "must use the plural payments heading when there is more than 1 subcontractor" in {
      val vm = SummarySubcontractorPaymentsViewModel(3, BigDecimal(100), BigDecimal(0), BigDecimal(0))
      vm.paymentsHeadingKey mustBe "monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.multiple"
    }

    "must format each payment row to 2 decimal places and keep the verification number" in {
      val vm = SummarySubcontractorPaymentsViewModel(
        subcontractorCount = 1,
        totalPayments = BigDecimal("100.5"),
        totalMaterialsCost = BigDecimal("40"),
        totalCisDeductions = BigDecimal("30.1"),
        subcontractors = Seq(
          SelectedSubcontractor(
            id = 1L,
            name = "Test Individual 1",
            totalPaymentsMade = Some(BigDecimal("100.5")),
            costOfMaterials = Some(BigDecimal("40")),
            totalTaxDeducted = Some(BigDecimal("30.1")),
            verificationNumber = Some("V1234567890")
          )
        )
      )

      vm.paymentRows mustBe Seq(
        SummarySubcontractorPaymentRow(
          name = "Test Individual 1",
          verificationNumber = "V1234567890",
          paymentsMade = "£100.50",
          costOfMaterials = "£40.00",
          taxDeducted = "£30.10"
        )
      )
    }

    "must sort payment rows by subcontractor name" in {
      val vm = SummarySubcontractorPaymentsViewModel(
        subcontractorCount = 2,
        totalPayments = BigDecimal(0),
        totalMaterialsCost = BigDecimal(0),
        totalCisDeductions = BigDecimal(0),
        subcontractors = Seq(
          SelectedSubcontractor(2L, "Zed Ltd", Some(BigDecimal(1)), Some(BigDecimal(0)), Some(BigDecimal(0))),
          SelectedSubcontractor(1L, "Amy Ltd", Some(BigDecimal(2)), Some(BigDecimal(0)), Some(BigDecimal(0)))
        )
      )

      vm.paymentRows.map(_.name) mustBe Seq("Amy Ltd", "Zed Ltd")
    }

    "must leave the verification number blank when it is not in session" in {
      val vm = SummarySubcontractorPaymentsViewModel(
        subcontractorCount = 1,
        totalPayments = BigDecimal(10),
        totalMaterialsCost = BigDecimal(0),
        totalCisDeductions = BigDecimal(0),
        subcontractors = Seq(
          SelectedSubcontractor(1L, "Amy Ltd", Some(BigDecimal(10)), Some(BigDecimal(0)), Some(BigDecimal(0)))
        )
      )

      vm.paymentRows.head.verificationNumber mustBe ""
    }
  }
}
