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

package config

import base.SpecBase
import play.api.Application

class FrontendAppConfigSpec extends SpecBase {
  "FrontendAppConfig" - {
    "must contain correct values for the provided configuration" in new Setup {
      appConfig.manageYourCisReturn mustBe
        "http://localhost:6996/construction-industry-scheme/management/manage-cis-return/"

      appConfig.incompleteReturnsUrl mustBe
        "http://localhost:6996/construction-industry-scheme/management/manage-your-cis-return/incomplete-returns"

      appConfig.submissionHistoryUrl mustBe
        "http://localhost:6996/construction-industry-scheme/management/history/view-tax-year-submission-history"

      appConfig.submissionHistoryUrlFor("client-123") mustBe
        "http://localhost:6996/construction-industry-scheme/management/history/client-123/view-tax-year-submission-history"

      appConfig.yourSubcontractorsUrl mustBe
        "http://localhost:6996/construction-industry-scheme/management/subcontractors/retrieve"

      appConfig.manageSubcontractorsUrl("1") mustBe
        "http://localhost:6996/construction-industry-scheme/management/manage-subcontractors/1"

      appConfig.verifySubcontractorsUrl mustBe
        "http://localhost:6998/construction-industry-scheme/subcontractor/verify/newest"

      appConfig.verifySubcontractorsStartUrl("1") mustBe
        "http://localhost:6998/construction-industry-scheme/subcontractor/verify/newest/start/1"
    }

    "must contain the monthly returns tax start day" in new Setup {
      appConfig.monthlyReturnsTaxStartDay mustBe 20
    }

    "must contain the monthly returns tax start month" in new Setup {
      appConfig.monthlyReturnsTaxStartMonth mustBe 11
    }

    "must contain the monthly returns supported years count" in new Setup {
      appConfig.monthlyReturnsSupportedYears mustBe 10
    }

    "exitSurveyUrl" - {
      "must be built from feedback-frontend service base URL" in new Setup {
        appConfig.exitSurveyUrl mustBe "http://localhost:9514/feedback/construction-industry-scheme"
      }
    }

  }

  trait Setup {
    val app: Application             = applicationBuilder().build()
    val appConfig: FrontendAppConfig = app.injector.instanceOf[FrontendAppConfig]
  }
}
