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

package models.amend

import play.api.libs.json.{Json, OFormat}
import uk.gov.hmrc.govukfrontend.views.viewmodels.checkboxes.CheckboxItem
import uk.gov.hmrc.govukfrontend.views.viewmodels.content.Text
import viewmodels.govuk.checkbox._
import models.monthlyreturns.Subcontractor as CisSubcontractor
import utils.Utils

case class Subcontractor(id: String, name: String)

object Subcontractor {
  implicit val format: OFormat[Subcontractor] = Json.format[Subcontractor]
}

case class WhichSubcontractorsToAddPageModel(
  subcontractors: Seq[Subcontractor],
  preSelectedIds: Set[String],
  status: Option[String],
  fullSubcontractors: Seq[CisSubcontractor]
)

object WhichSubcontractorsToAdd {

  def checkboxItems(subcontractors: Seq[Subcontractor], preSelectedIds: Set[String] = Set.empty): Seq[CheckboxItem] =
    Utils.sortByName(subcontractors)(_.name).zipWithIndex.map { case (sub, index) =>
      CheckboxItemViewModel(
        content = Text(sub.name),
        fieldId = "value",
        index = index,
        value = sub.id
      ).copy(checked = preSelectedIds.contains(sub.id), name = Some("value[]"))
    }
}
