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

import models.UserAnswers
import pages.monthlyreturns.{CisIdPage, DateConfirmPaymentsPage, ReturnTypePage}
import play.api.libs.json.{Json, OFormat}

case class DeleteUnsubmittedMonthlyReturnRequest(
  instanceId: String,
  taxYear: Int,
  taxMonth: Int,
  amendment: String
)

object DeleteUnsubmittedMonthlyReturnRequest {
  given format: OFormat[DeleteUnsubmittedMonthlyReturnRequest] = Json.format[DeleteUnsubmittedMonthlyReturnRequest]

  def fromUserAnswers(ua: UserAnswers): DeleteUnsubmittedMonthlyReturnRequest = {
    val instanceId = ua.get(CisIdPage).getOrElse(throw new RuntimeException("Missing instanceId"))
    val monthYear  =
      ua.get(DateConfirmPaymentsPage).getOrElse(throw new RuntimeException("Missing confirmed payment date"))
    val returnType = ua.get(ReturnTypePage).getOrElse(throw new RuntimeException("Missing return type"))

    DeleteUnsubmittedMonthlyReturnRequest(
      instanceId = instanceId,
      taxYear = monthYear.getYear,
      taxMonth = monthYear.getMonthValue,
      amendment = returnType.amendmentFlag
    )
  }

  // Multi-tab: Build the cancellation request using ID-scoped monthly return answers.
  def fromUserAnswers(
    ua: UserAnswers,
    id: String
  ): DeleteUnsubmittedMonthlyReturnRequest = {
    val instanceId = ua.get(CisIdPage(id)).getOrElse(throw new RuntimeException("Missing instanceId"))
    val monthYear  = ua
      .get(DateConfirmPaymentsPage(id))
      .getOrElse(throw new RuntimeException("Missing confirmed payment date"))
    val returnType = ua.get(ReturnTypePage(id)).getOrElse(throw new RuntimeException("Missing return type"))

    DeleteUnsubmittedMonthlyReturnRequest(
      instanceId = instanceId,
      taxYear = monthYear.getYear,
      taxMonth = monthYear.getMonthValue,
      amendment = returnType.amendmentFlag
    )
  }
}
