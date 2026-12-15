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
import play.api.i18n.Messages
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import uk.gov.hmrc.govukfrontend.views.viewmodels.summarylist.SummaryListRow
import utils.MoneyFormat
import viewmodels.govuk.summarylist._
import viewmodels.implicits._

import java.text.Collator
import java.util.Locale

case class SummarySubcontractorPaymentRow(
  name: String,
  verificationNumber: String,
  paymentsMade: String,
  costOfMaterials: String,
  taxDeducted: String
)

case class SummarySubcontractorPaymentsViewModel(
  subcontractorCount: Int,
  rows: Seq[SummaryListRow],
  paymentRows: Seq[SummarySubcontractorPaymentRow]
) {

  def paymentsHeadingKey: String =
    if (subcontractorCount == 1) {
      "monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.single"
    } else {
      "monthlyreturns.summarySubcontractorPayments.paymentsMade.heading.multiple"
    }
}

object SummarySubcontractorPaymentsViewModel {

  private def formatAmount(amt: BigDecimal): String =
    s"£${MoneyFormat.twoDp(amt)}"

  private def sortByName(subcontractors: Seq[SelectedSubcontractor]): Seq[SelectedSubcontractor] = {
    val collator = Collator.getInstance(Locale.UK)
    collator.setStrength(Collator.SECONDARY)
    subcontractors.sortWith { (left, right) =>
      val (leftName, rightName) = (left.name.trim, right.name.trim)
      if (leftName.isEmpty != rightName.isEmpty) {
        rightName.isEmpty
      } else {
        collator.compare(leftName, rightName) < 0
      }
    }
  }

  def apply(
    subcontractorCount: Int,
    totalPayments: BigDecimal,
    totalMaterialsCost: BigDecimal,
    totalCisDeductions: BigDecimal,
    subcontractors: Seq[SelectedSubcontractor] = Nil
  )(implicit messages: Messages): SummarySubcontractorPaymentsViewModel =
    SummarySubcontractorPaymentsViewModel(
      subcontractorCount = subcontractorCount,
      rows = Seq(
        SummaryListRowViewModel(
          key = "monthlyreturns.summarySubcontractorPayments.totalPayments.label",
          value = ValueViewModel(Text(formatAmount(totalPayments)))
        ),
        SummaryListRowViewModel(
          key = "monthlyreturns.summarySubcontractorPayments.totalMaterialsCost.label",
          value = ValueViewModel(Text(formatAmount(totalMaterialsCost)))
        ),
        SummaryListRowViewModel(
          key = "monthlyreturns.summarySubcontractorPayments.totalCisDeductions.label",
          value = ValueViewModel(Text(formatAmount(totalCisDeductions)))
        )
      ),
      paymentRows = sortByName(subcontractors).map { subcontractor =>
        SummarySubcontractorPaymentRow(
          name = subcontractor.name,
          verificationNumber = subcontractor.verificationNumber.getOrElse(""),
          paymentsMade = formatAmount(subcontractor.totalPaymentsMade.getOrElse(BigDecimal(0))),
          costOfMaterials = formatAmount(subcontractor.costOfMaterials.getOrElse(BigDecimal(0))),
          taxDeducted = formatAmount(subcontractor.totalTaxDeducted.getOrElse(BigDecimal(0)))
        )
      }
    )
}
