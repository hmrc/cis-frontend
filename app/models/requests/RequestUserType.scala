/*
 * Copyright 2025 HM Revenue & Customs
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

package models.requests

import play.api.libs.typedmap.TypedKey
import play.api.mvc.RequestHeader

object RequestUserType {

  /** The client a request is scoped to, set by MultiTabAction once the CIS id has been checked. */
  val CisIdKey: TypedKey[String] = TypedKey[String]("serviceHomeCisId")

  /** Marks a request as coming from an agent on pages that are not behind an identifier action (e.g. error pages). */
  val IsAgentKey: TypedKey[Boolean] = TypedKey[Boolean]("isAgent")

  /** The client the request is working on: the id set by MultiTabAction, or failing that the one a CisIdDataRequest
    * already carries. The service home controller re-checks the id against the agent's authorised clients.
    */
  def cisId(rh: RequestHeader): Option[String] =
    rh.attrs.get(CisIdKey).orElse {
      rh match {
        case r: CisIdDataRequest[?] => Some(r.cisId)
        case _                      => None
      }
    }

  def isAgent(rh: RequestHeader): Boolean = rh match {
    case r: IdentifierRequest[?]   => r.isAgent
    case r: OptionalDataRequest[?] => r.isAgent
    case r: DataRequestFields[?]   => r.isAgent
    case _                         => rh.attrs.get(IsAgentKey).contains(true)
  }
}
