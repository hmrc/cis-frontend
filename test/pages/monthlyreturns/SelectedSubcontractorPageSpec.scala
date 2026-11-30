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

package pages.monthlyreturns

import base.SpecBase
import models.monthlyreturns.SelectedSubcontractor
import play.api.libs.json.JsPath

class SelectedSubcontractorPageSpec extends SpecBase {

  private val index  = 0
  private val testId = "testId"

  "SelectedSubcontractorIdPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorIdPage(index).path mustBe (JsPath \ "subcontractors" \ index.toString \ "subcontractorId")
      SelectedSubcontractorIdPage(index).toString mustBe "subcontractorId"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorIdPage(
        index,
        Some(testId)
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "subcontractorId")
      SelectedSubcontractorIdPage(index, Some(testId)).toString mustBe "subcontractorId"
    }
  }

  "SelectedSubcontractorNamePage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorNamePage(index).path mustBe (JsPath \ "subcontractors" \ index.toString \ "name")
      SelectedSubcontractorNamePage(index).toString mustBe "name"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorNamePage(
        index,
        Some(testId)
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "name")
      SelectedSubcontractorNamePage(index, Some(testId)).toString mustBe "name"
    }
  }

  "SelectedSubcontractorPaymentsMadePage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorPaymentsMadePage(
        index
      ).path mustBe (JsPath \ "subcontractors" \ index.toString \ "totalPaymentsMade")
      SelectedSubcontractorPaymentsMadePage(index).toString mustBe "totalPaymentsMade"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorPaymentsMadePage(
        index,
        Some(testId)
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "totalPaymentsMade")
      SelectedSubcontractorPaymentsMadePage(index, Some(testId)).toString mustBe "totalPaymentsMade"
    }
  }

  "SelectedSubcontractorMaterialCostsPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorMaterialCostsPage(
        index
      ).path mustBe (JsPath \ "subcontractors" \ index.toString \ "costOfMaterials")
      SelectedSubcontractorMaterialCostsPage(index).toString mustBe "costOfMaterials"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorMaterialCostsPage(
        index,
        Some(testId)
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "costOfMaterials")
      SelectedSubcontractorMaterialCostsPage(index, Some(testId)).toString mustBe "costOfMaterials"
    }
  }

  "SelectedSubcontractorTaxDeductedPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorTaxDeductedPage(
        index
      ).path mustBe (JsPath \ "subcontractors" \ index.toString \ "totalTaxDeducted")
      SelectedSubcontractorTaxDeductedPage(index).toString mustBe "totalTaxDeducted"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorTaxDeductedPage(
        index,
        Some(testId)
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "totalTaxDeducted")
      SelectedSubcontractorTaxDeductedPage(index, Some(testId)).toString mustBe "totalTaxDeducted"
    }
  }

  "SelectedSubcontractorPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorPage(index).path mustBe (JsPath \ "subcontractors" \ index.toString)
      SelectedSubcontractorPage(index).toString mustBe "subcontractor-0"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorPage(
        index,
        Some(testId)
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString)
      SelectedSubcontractorPage(index, Some(testId)).toString mustBe "subcontractor-0"
    }
  }

  "SelectedSubcontractorPage.all" - {

    "have the correct path and toString" in {
      SelectedSubcontractorPage.all.path mustBe (JsPath \ "subcontractors")
      SelectedSubcontractorPage.all.toString mustBe "subcontractors"
    }

    "have the correct path and toString with id" in {
      SelectedSubcontractorPage.all(Some(testId)).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors")
      SelectedSubcontractorPage.all(Some(testId)).toString mustBe "subcontractors"
    }

    "have the correct path with id" in {
      SelectedSubcontractorPage.all("test-id").path mustBe (JsPath \ "monthlyReturn" \ "test-id" \ "subcontractors")
    }

    "have the correct toString with id" in {
      SelectedSubcontractorPage.all("test-id").toString mustBe "subcontractors"
    }
  }

  // Multi-tab
  "SelectedSubcontractorIdForFlowPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorIdForFlowPage(
        testId,
        index
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "subcontractorId")
      SelectedSubcontractorIdForFlowPage(testId, index).toString mustBe "subcontractorId"
    }
  }

  "SelectedSubcontractorNameForFlowPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorNameForFlowPage(
        testId,
        index
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "name")
      SelectedSubcontractorNameForFlowPage(testId, index).toString mustBe "name"
    }
  }

  "SelectedSubcontractorPaymentsMadeForFlowPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorPaymentsMadeForFlowPage(
        testId,
        index
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "totalPaymentsMade")
      SelectedSubcontractorPaymentsMadeForFlowPage(testId, index).toString mustBe "totalPaymentsMade"
    }
  }

  "SelectedSubcontractorMaterialCostsForFlowPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorMaterialCostsForFlowPage(
        testId,
        index
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "costOfMaterials")
      SelectedSubcontractorMaterialCostsForFlowPage(testId, index).toString mustBe "costOfMaterials"
    }
  }

  "SelectedSubcontractorTaxDeductedForFlowPage" - {

    "have the correct path and toString" in {
      SelectedSubcontractorTaxDeductedForFlowPage(
        testId,
        index
      ).path mustBe (JsPath \ "monthlyReturn" \ testId \ "subcontractors" \ index.toString \ "totalTaxDeducted")
      SelectedSubcontractorTaxDeductedForFlowPage(testId, index).toString mustBe "totalTaxDeducted"
    }
  }

  "SelectedSubcontractorForFlowPage" - {

    val id = "org_flow-1"

    "have the correct scoped path" in {
      SelectedSubcontractorForFlowPage(id, index).path mustBe
        (JsPath \ "monthlyReturn" \ id \ "subcontractors" \ index.toString)
    }

    "use different paths for different journeys" in {
      SelectedSubcontractorForFlowPage("org_flow-1", index).path must not be
        SelectedSubcontractorForFlowPage("org_flow-2", index).path
    }

    "use different paths for different indexes" in {
      SelectedSubcontractorForFlowPage(id, 1).path must not be
        SelectedSubcontractorForFlowPage(id, 2).path
    }

    "have the same toString as the legacy page" in {
      SelectedSubcontractorForFlowPage(id, index).toString mustBe "subcontractor-0"
      SelectedSubcontractorForFlowPage(id, 3).toString mustBe SelectedSubcontractorPage(3).toString
    }

    "retain the legacy unscoped paths" in {
      SelectedSubcontractorPage(index).path mustBe (JsPath \ "subcontractors" \ index.toString)
      SelectedSubcontractorPage.all.path mustBe (JsPath \ "subcontractors")
    }
  }

  "SelectedSubcontractorForFlowPage.all" - {

    val id = "org_flow-1"

    "have the correct scoped path" in {
      SelectedSubcontractorPage.all(id).path mustBe (JsPath \ "monthlyReturn" \ id \ "subcontractors")
    }

    "use different paths for different journeys" in {
      SelectedSubcontractorPage.all("org_flow-1").path must not be
        SelectedSubcontractorPage.all("org_flow-2").path
    }

    "have the correct toString" in {
      SelectedSubcontractorPage.all(id).toString mustBe "subcontractors"
    }
  }

  "SelectedSubcontractorForFlowPage with UserAnswers" - {

    val firstId       = "org_flow-1"
    val secondId      = "org_flow-2"
    val subcontractor =
      SelectedSubcontractor(
        id = 1L,
        name = "Test Subcontractor",
        totalPaymentsMade = Some(BigDecimal(100)),
        costOfMaterials = Some(BigDecimal(20)),
        totalTaxDeducted = Some(BigDecimal(10))
      )

    "store and retrieve a subcontractor under the scoped path" in {
      val ua = emptyUserAnswers
        .set(SelectedSubcontractorForFlowPage(firstId, 1), subcontractor)
        .success
        .value

      ua.get(SelectedSubcontractorForFlowPage(firstId, 1)) mustBe Some(subcontractor)
      ua.get(SelectedSubcontractorPage.all(firstId)).exists(_.nonEmpty) mustBe true
    }

    "not write to the legacy unscoped keys" in {
      val ua = emptyUserAnswers
        .set(SelectedSubcontractorForFlowPage(firstId, 1), subcontractor)
        .success
        .value

      ua.get(SelectedSubcontractorPage(1)) mustBe None
      ua.get(SelectedSubcontractorPage.all) mustBe None
    }

    "not read answers belonging to another journey" in {
      val ua = emptyUserAnswers
        .set(SelectedSubcontractorForFlowPage(firstId, 1), subcontractor)
        .success
        .value

      ua.get(SelectedSubcontractorForFlowPage(secondId, 1)) mustBe None
      ua.get(SelectedSubcontractorPage.all(secondId)).exists(_.nonEmpty) mustBe false
    }

    "clear only the scoped subcontractors when removing all" in {
      val ua = emptyUserAnswers
        .set(SelectedSubcontractorForFlowPage(firstId, 1), subcontractor)
        .success
        .value
        .set(SelectedSubcontractorForFlowPage(secondId, 1), subcontractor)
        .success
        .value
        .remove(SelectedSubcontractorPage.all(firstId))
        .success
        .value

      ua.get(SelectedSubcontractorForFlowPage(firstId, 1)) mustBe None
      ua.get(SelectedSubcontractorForFlowPage(secondId, 1)) mustBe Some(subcontractor)
    }
  }
}
