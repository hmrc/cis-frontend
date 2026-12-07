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

import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatest.OptionValues
import play.api.libs.json.Json
import uk.gov.hmrc.govukfrontend.views.viewmodels.checkboxes.CheckboxItem

class WhichSubcontractorsToAddSpec extends AnyFreeSpec with Matchers with OptionValues {

  "Subcontractor" - {

    "must serialise and deserialise" in {
      val sub  = Subcontractor("1", "Alice, A")
      val json = Json.toJson(sub)

      json.as[Subcontractor] mustEqual sub
    }
  }

  "WhichSubcontractorsToAddPageModel" - {

    "must contain the supplied subcontractors, pre-selected ids and status" in {
      val subcontractors = Seq(
        Subcontractor("1", "Alice, A"),
        Subcontractor("2", "Bob, B")
      )

      val model = WhichSubcontractorsToAddPageModel(
        subcontractors = subcontractors,
        preSelectedIds = Set("2"),
        status = Some("Incomplete"),
        fullSubcontractors = Seq.empty
      )

      model.subcontractors mustEqual subcontractors
      model.preSelectedIds mustEqual Set("2")
      model.status mustEqual Some("Incomplete")
      model.fullSubcontractors mustEqual Seq.empty
    }
  }

  "WhichSubcontractorsToAdd" - {

    "checkboxItems must return one item per subcontractor sorted by name" in {
      val subs  = Seq(Subcontractor("2", "Bob, B"), Subcontractor("1", "Alice, A"))
      val items = WhichSubcontractorsToAdd.checkboxItems(subs)

      items.length mustEqual 2
      items.head.value mustEqual "1"
      items(1).value mustEqual "2"
    }

    "checkboxItems must mark pre-selected items as checked" in {
      val subs  = Seq(Subcontractor("1", "Alice, A"), Subcontractor("2", "Bob, B"))
      val items = WhichSubcontractorsToAdd.checkboxItems(subs, Set("2"))

      items.head.checked mustEqual false
      items(1).checked mustEqual true
    }

    "checkboxItems must leave all items unchecked when no pre-selected ids are supplied" in {
      val subs  = Seq(Subcontractor("1", "Alice, A"), Subcontractor("2", "Bob, B"))
      val items = WhichSubcontractorsToAdd.checkboxItems(subs)

      items.forall(!_.checked) mustEqual true
    }

    "checkboxItems must return items of type CheckboxItem" in {
      val subs  = Seq(Subcontractor("1", "Alice, A"), Subcontractor("2", "Bob, B"))
      val items = WhichSubcontractorsToAdd.checkboxItems(subs)

      items.foreach(_ mustBe a[CheckboxItem])
    }

    "checkboxItems must sort case-insensitively" in {
      val subs  = Seq(
        Subcontractor("1", "Smith, Alex"),
        Subcontractor("2", "de Silva Ltd"),
        Subcontractor("3", "Anderson, Blake")
      )
      val items = WhichSubcontractorsToAdd.checkboxItems(subs)

      items.map(_.value) mustEqual Seq("3", "2", "1")
    }

  }
}
