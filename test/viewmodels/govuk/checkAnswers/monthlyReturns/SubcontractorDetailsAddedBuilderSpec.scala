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

package viewmodels.govuk.checkAnswers.monthlyReturns

import base.SpecBase
import models.monthlyreturns.SelectedSubcontractor
import models.{CheckMode, NormalMode, UserAnswers}
import pages.monthlyreturns.{OriginalSubcontractorCountPage, SelectedSubcontractorPage}
import play.api.libs.json.Json
import viewmodels.checkAnswers.monthlyreturns.{SubcontractorDetailsAddedBuilder, SubcontractorDetailsAddedRow}

import java.time.Instant

class SubcontractorDetailsAddedBuilderSpec extends SpecBase {

  private def baseUa: UserAnswers =
    UserAnswers(id = "test-user", data = Json.obj(), lastUpdated = Instant.now)

  private def uaWithSubcontractors(subs: (Int, SelectedSubcontractor)*): UserAnswers =
    subs.foldLeft(baseUa) { case (ua, (idx, sub)) =>
      ua.set(SelectedSubcontractorPage(idx), sub).getOrElse(ua)
    }

  private def completeSub(
    id: Long,
    name: String,
    payments: BigDecimal = 1,
    materials: BigDecimal = 1,
    tax: BigDecimal = 1
  ): SelectedSubcontractor =
    SelectedSubcontractor(
      id = id,
      name = name,
      totalPaymentsMade = Some(payments),
      costOfMaterials = Some(materials),
      totalTaxDeducted = Some(tax)
    )

  private def incompleteSub(id: Long, name: String): SelectedSubcontractor =
    SelectedSubcontractor(
      id = id,
      name = name,
      totalPaymentsMade = None,
      costOfMaterials = None,
      totalTaxDeducted = None
    )

  "SubcontractorDetailsAddedBuilder.build" - {

    "must return Some(viewModel) sorted 'A-Z' with hasIncomplete=true, display all rows" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1001L, "TyneWear Ltd", payments = 1000, materials = 200, tax = 200),
        2 -> incompleteSub(1002L, "Northern Trades Ltd"),
        3 -> incompleteSub(1003L, "BuildRight Construction")
      ).set(OriginalSubcontractorCountPage, 3).get

      val vm = SubcontractorDetailsAddedBuilder.build(ua).value

      vm.hasIncomplete mustBe true
      vm.showYesNo mustBe false
      vm.rows mustBe Seq(
        SubcontractorDetailsAddedRow(
          index = 3,
          subcontractorId = 1003L,
          name = "BuildRight Construction",
          detailsAdded = false,
          changeLabel = "monthlyreturns.subcontractorDetailsAdded.add",
          changeCall = controllers.monthlyreturns.routes.PaymentDetailsController
            .onPageLoad(NormalMode, 3, None),
          removeCall = controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
            .onPageLoad(CheckMode, 3)
        ),
        SubcontractorDetailsAddedRow(
          index = 2,
          subcontractorId = 1002L,
          name = "Northern Trades Ltd",
          detailsAdded = false,
          changeLabel = "monthlyreturns.subcontractorDetailsAdded.add",
          changeCall = controllers.monthlyreturns.routes.PaymentDetailsController
            .onPageLoad(NormalMode, 2, None),
          removeCall = controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
            .onPageLoad(CheckMode, 2)
        ),
        SubcontractorDetailsAddedRow(
          index = 1,
          subcontractorId = 1001L,
          name = "TyneWear Ltd",
          detailsAdded = true,
          changeLabel = "monthlyreturns.subcontractorDetailsAdded.amend",
          changeCall = controllers.monthlyreturns.routes.ChangeAnswersTotalPaymentsController
            .onPageLoad(1),
          removeCall = controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
            .onPageLoad(CheckMode, 1)
        )
      )
    }

    "must showYesNo when not all original subcontractors are selected" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(2001L, "A Ltd"),
        2 -> completeSub(2002L, "B Ltd")
      ).set(OriginalSubcontractorCountPage, 3).get

      val vm = SubcontractorDetailsAddedBuilder.build(ua).value

      vm.showYesNo mustBe true
    }

    "must not showYesNo when all original subcontractors are selected" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(2001L, "A Ltd"),
        2 -> completeSub(2002L, "B Ltd")
      ).set(OriginalSubcontractorCountPage, 2).get

      val vm = SubcontractorDetailsAddedBuilder.build(ua).value

      vm.showYesNo mustBe false
    }

    "must showYesNo when original subcontractor count is not available" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(2001L, "A Ltd"),
        2 -> completeSub(2002L, "B Ltd")
      )

      val vm = SubcontractorDetailsAddedBuilder.build(ua).value

      vm.showYesNo mustBe true
    }

    "must return Some(viewModel) with hasIncomplete=false and multiple heading when more than one completed" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(2001L, "A Ltd"),
        2 -> completeSub(2002L, "B Ltd")
      )

      val vm = SubcontractorDetailsAddedBuilder.build(ua).value

      vm.hasIncomplete mustBe false
      vm.rows.map(_.name) mustBe Seq("A Ltd", "B Ltd")
      vm.rows.foreach(_.detailsAdded mustBe true)

      vm.headingKey mustBe "monthlyreturns.subcontractorDetailsAdded.heading.multiple"
      vm.headingArgs mustBe Seq(Integer.valueOf(2))
    }

    "must return None when zero subcontractors have details added" in {
      val ua = uaWithSubcontractors(
        1 -> incompleteSub(1L, "Incomplete 1"),
        2 -> incompleteSub(2L, "Incomplete 2")
      )

      SubcontractorDetailsAddedBuilder.build(ua).value.rows mustBe Seq(
        SubcontractorDetailsAddedRow(
          index = 1,
          subcontractorId = 1L,
          name = "Incomplete 1",
          detailsAdded = false,
          changeLabel = "monthlyreturns.subcontractorDetailsAdded.add",
          changeCall = controllers.monthlyreturns.routes.PaymentDetailsController
            .onPageLoad(NormalMode, 1, None),
          removeCall = controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
            .onPageLoad(CheckMode, 1)
        ),
        SubcontractorDetailsAddedRow(
          index = 2,
          subcontractorId = 2L,
          name = "Incomplete 2",
          detailsAdded = false,
          changeLabel = "monthlyreturns.subcontractorDetailsAdded.add",
          changeCall = controllers.monthlyreturns.routes.PaymentDetailsController
            .onPageLoad(NormalMode, 2, None),
          removeCall = controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
            .onPageLoad(CheckMode, 2)
        )
      )
    }

    "must sort rows A-Z by name regardless of the order they were added" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1L, "Smith, John"),
        2 -> completeSub(2L, "Adams, Zoe"),
        3 -> completeSub(3L, "Jones, Amy")
      )

      SubcontractorDetailsAddedBuilder.build(ua).value.rows.map(_.name) mustBe Seq(
        "Adams, Zoe",
        "Jones, Amy",
        "Smith, John"
      )
    }

    "must keep each row's original index and id after sorting" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(11L, "Smith, John"),
        2 -> completeSub(22L, "Adams, Zoe")
      )

      val rows = SubcontractorDetailsAddedBuilder.build(ua).value.rows

      rows.map(r => (r.name, r.index, r.subcontractorId)) mustBe Seq(("Adams, Zoe", 2, 22L), ("Smith, John", 1, 11L))
    }

    "must sort case-insensitivity" in {
      val ua = uaWithSubcontractors(
        1 -> completeSub(1L, "zebra Ltd"),
        2 -> completeSub(1L, "Alpha Ltd"),
        3 -> completeSub(1L, "bravo Ltd")
      )

      SubcontractorDetailsAddedBuilder.build(ua).value.rows.map(_.name) mustBe Seq(
        "Alpha Ltd",
        "bravo Ltd",
        "zebra Ltd"
      )
    }

    "must order subcontractors with the same name by index" in {
      val ua = uaWithSubcontractors(
        2 -> completeSub(2L, "Smith, John"),
        1 -> completeSub(2L, "Smith, John")
      )

      SubcontractorDetailsAddedBuilder.build(ua).value.rows.map(_.index) mustBe Seq(1, 2)
    }

  }
}
