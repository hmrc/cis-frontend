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
import models.{CheckMode, NormalMode, UserAnswers}
import pages.amend.AmendmentDetailsPage
import pages.monthlyreturns.{OriginalSubcontractorCountPage, SelectedSubcontractorPage}
import utils.Utils

import java.util.{Locale, UUID}

object SubcontractorDetailsAddedBuilder {

  private def selectedSubcontractors(ua: UserAnswers, id: Option[String]): Map[Int, SelectedSubcontractor] =
    id match {
      case Some(value) => ua.get(SelectedSubcontractorPage.all(value)).getOrElse(Map.empty)
      case None        => ua.get(SelectedSubcontractorPage.all).getOrElse(Map.empty)
    }

  private def detailsAdded(sub: SelectedSubcontractor): Boolean =
    sub.totalPaymentsMade.isDefined && sub.costOfMaterials.isDefined && sub.totalTaxDeducted.isDefined

  private def headingKeyAndArgs(addedCount: Int): (String, Seq[AnyRef]) =
    if (addedCount == 1) {
      ("monthlyreturns.subcontractorDetailsAdded.heading.single", Seq.empty)
    } else {
      ("monthlyreturns.subcontractorDetailsAdded.heading.multiple", Seq(addedCount.asInstanceOf[AnyRef]))
    }

  def build(ua: UserAnswers, id: Option[String] = None): Option[SubcontractorDetailsAddedViewModel] = {
    val isAmendment                = id match {
      case Some(value) => ua.get(AmendmentDetailsPage(value)).isDefined
      case None        => ua.get(AmendmentDetailsPage).isDefined
    }
    val subcontractorByIndex       = selectedSubcontractors(ua, id)
    val originalSubcontractorCount = id match {
      case Some(value) => ua.get(OriginalSubcontractorCountPage(value))
      case None        => ua.get(OriginalSubcontractorCountPage)
    }
    val indexes                    = subcontractorByIndex.keys.toSeq.sorted

    if (indexes.isEmpty) {
      None
    } else {
      val rows: Seq[SubcontractorDetailsAddedRow] =
        indexes
          .flatMap { index =>
            subcontractorByIndex.get(index).map { sub =>

              val added      = detailsAdded(sub)
              val changeCall =
                if (added) {
                  id match {
                    case Some(value) =>
                      controllers.monthlyreturns.routes.ChangeAnswersTotalPaymentsController
                        .onPageLoadWithId(UUID.fromString(value), index)
                    case None        =>
                      controllers.monthlyreturns.routes.ChangeAnswersTotalPaymentsController.onPageLoad(index)
                  }
                } else {
                  id match {
                    case Some(value) =>
                      controllers.monthlyreturns.routes.PaymentDetailsController
                        .onPageLoadWithId(UUID.fromString(value), NormalMode, index, None)
                    case None        =>
                      controllers.monthlyreturns.routes.PaymentDetailsController.onPageLoad(NormalMode, index, None)
                  }
                }

              SubcontractorDetailsAddedRow(
                index = index,
                subcontractorId = sub.id,
                name = sub.name,
                detailsAdded = added,
                changeLabel = if (added) { "monthlyreturns.subcontractorDetailsAdded.amend" }
                else { "monthlyreturns.subcontractorDetailsAdded.add" },
                changeCall = changeCall,
                removeCall = id match {
                  case Some(value) =>
                    controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
                      .onPageLoadWithId(UUID.fromString(value), CheckMode, index)

                  case None =>
                    controllers.monthlyreturns.routes.ConfirmSubcontractorRemovalController
                      .onPageLoad(CheckMode, index)
                }
              )
            }
          }

      val sortedRows     = Utils.sortByName(rows)
      val hasIncomplete  = sortedRows(_.name).exists(!_.detailsAdded)
      val addedCount     = sortedRows(_.name).size
      val notAllSelected = originalSubcontractorCount.forall(_ != addedCount)

      val (key, args) = headingKeyAndArgs(addedCount)
      Some(
        SubcontractorDetailsAddedViewModel(
          headingKey = key,
          headingArgs = args,
          rows = sortedRows(_.name),
          hasIncomplete = hasIncomplete,
          isAmendment = isAmendment,
          showYesNo = notAllSelected
        )
      )
    }
  }
}
