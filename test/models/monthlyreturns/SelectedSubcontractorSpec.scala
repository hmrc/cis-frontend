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

package models.monthlyreturns

import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.libs.json.*

class SelectedSubcontractorSpec extends AnyWordSpec with Matchers {

  "SelectedSubcontractor JSON format" should {

    "round-trip (writes -> reads) with all fields populated" in {
      val model = SelectedSubcontractor(
        id = 123L,
        name = "Test Subcontractor Ltd",
        totalPaymentsMade = Some(1500.50),
        costOfMaterials = Some(250.00),
        totalTaxDeducted = Some(300.10)
      )

      val js = Json.toJson(model)
      js.as[SelectedSubcontractor] mustBe model
    }

    "round-trip (writes -> reads) with only required fields" in {
      val model = SelectedSubcontractor(
        id = 456L,
        name = "Minimal Subcontractor",
        totalPaymentsMade = None,
        costOfMaterials = None,
        totalTaxDeducted = None
      )

      val js = Json.toJson(model)
      js.as[SelectedSubcontractor] mustBe model
    }

    "parse minimal JSON with only required fields" in {
      val json =
        Json.parse(
          """
            |{
            |  "id": 789,
            |  "name": "JSON Subcontractor"
            |}
          """.stripMargin
        )

      val parsed = json.as[SelectedSubcontractor]
      parsed.id mustBe 789L
      parsed.name mustBe "JSON Subcontractor"
      parsed.totalPaymentsMade mustBe None
      parsed.costOfMaterials mustBe None
      parsed.totalTaxDeducted mustBe None
      parsed.verificationNumber mustBe None
    }

    "parse JSON with all fields populated" in {
      val json =
        Json.parse(
          """
            |{
            |  "id": 100,
            |  "name": "Full Subcontractor",
            |  "totalPaymentsMade": 2000.75,
            |  "costOfMaterials": 500.25,
            |  "totalTaxDeducted": 400.00
            |}
          """.stripMargin
        )

      val parsed = json.as[SelectedSubcontractor]
      parsed.id mustBe 100L
      parsed.name mustBe "Full Subcontractor"
      parsed.totalPaymentsMade mustBe Some(2000.75)
      parsed.costOfMaterials mustBe Some(500.25)
      parsed.totalTaxDeducted mustBe Some(400.00)
      parsed.verificationNumber mustBe None
    }

    "round-trip a verification number when one is stored" in {
      val model = SelectedSubcontractor(
        id = 123L,
        name = "Test Subcontractor Ltd",
        totalPaymentsMade = Some(1500.50),
        costOfMaterials = Some(250.00),
        totalTaxDeducted = Some(300.10),
        verificationNumber = Some("V1234567890")
      )

      Json.toJson(model).as[SelectedSubcontractor] mustBe model
    }

    "fail to parse when id is missing" in {
      val json =
        Json.parse(
          """
            |{
            |  "name": "Missing Id"
            |}
          """.stripMargin
        )

      json.validate[SelectedSubcontractor].isError mustBe true
    }

    "fail to parse when name is missing" in {
      val json =
        Json.parse(
          """
            |{
            |  "id": 123
            |}
          """.stripMargin
        )

      json.validate[SelectedSubcontractor].isError mustBe true
    }
  }
}
