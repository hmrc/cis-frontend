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

package config

import com.google.inject.{Inject, Singleton}
import play.api.Configuration
import play.api.i18n.Lang
import play.api.mvc.RequestHeader

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

@Singleton
class FrontendAppConfig @Inject() (configuration: Configuration) {

  lazy val host: String    = configuration.get[String]("host")
  lazy val appName: String = configuration.get[String]("appName")

  private lazy val contactHost                     = configuration.get[String]("contact-frontend.host")
  private lazy val cisManageFrontendUrl            = configuration.get[String]("cis-manage-frontend.host")
  private lazy val returnsLandingPagePath          = configuration.get[String]("urls.returnsLandingPagePath")
  private lazy val cisContractorFinalValidationUrl = configuration.get[String]("urls.cisContractorFinalValidation")
  private lazy val contactFormServiceIdentifier    = configuration.get[String]("contact-frontend.serviceId")

  def feedbackUrl(implicit request: RequestHeader): String =
    s"$contactHost/contact/beta-feedback?service=$contactFormServiceIdentifier&backUrl=${host + request.uri}"

  lazy val loginUrl: String                                  = configuration.get[String]("urls.login")
  lazy val loginContinueUrl: String                          = configuration.get[String]("urls.loginContinue")
  lazy val signOutUrl: String                                = configuration.get[String]("urls.signOut")
  lazy val govUkCISGuidanceUrl: String                       = configuration.get[String]("urls.govUkCISGuidance")
  lazy val constructionIndustryAgentAccountUrl: String       =
    configuration.get[String]("urls.constructionIndustryAgentAccount")
  lazy val constructionIndustryOrgAccountUrl: String         = configuration.get[String]("urls.constructionIndustryOrgAccount")
  lazy val hmrcOnlineServiceDeskUrl: String                  = configuration.get[String]("urls.hmrcOnlineServiceDesk")
  lazy val manageYourCisReturn: String                       = configuration.get[String]("urls.manageYourCisReturn")
  lazy val signIntoCISUrl: String                            = configuration.get[String]("urls.signIntoCIS")
  lazy val contactHMRCUrl: String                            = configuration.get[String]("urls.contactHMRC")
  lazy val incompleteReturnsUrl: String                      = configuration.get[String]("urls.incompleteReturns")
  lazy val submissionHistoryUrl: String                      = configuration.get[String]("urls.submissionHistory")
  def submissionHistoryUrlFor(instanceId: String): String    = {
    val historyPath = "/view-tax-year-submission-history"
    s"${submissionHistoryUrl.stripSuffix(historyPath)}/${urlEncode(instanceId)}$historyPath"
  }
  lazy val yourSubcontractorsUrl: String                     = configuration.get[String]("urls.yourSubcontractors")
  lazy val portalAccountBaseUrl: String                      = configuration.get[String]("portal-account.host")
  lazy val authoriseClientRequestPath: String                = configuration.get[String]("urls.authoriseClientRequest")
  lazy val taxAgentsAndAdvisorsAuthorisationFormsUrl: String =
    configuration.get[String]("urls.taxAgentsAndAdvisorsAuthorisationForms")
  lazy val clientListSearchUrl: String                       = configuration.get[String]("urls.clientListSearch")
  lazy val agentClientListUrl: String                        =
    s"$cisManageFrontendUrl/construction-industry-scheme/management/agent/your-clients"

  lazy val verifySubcontractorsUrl: String = configuration.get[String]("urls.verifySubcontractors")

  def yourSubcontractorsUrlFor(cisId: String): String =
    s"${yourSubcontractorsUrl.stripSuffix("/retrieve")}/${urlEncode(cisId)}/get-subcontractor-list"
  
  /** Multi-tab entry to the verify journey: contractor-frontend starts a new flow id for the given client. */
  def verifySubcontractorsStartUrl(cisId: String): String =
    s"$verifySubcontractorsUrl/start/${urlEncode(cisId)}"

  private lazy val manageSubcontractorsBaseUrl: String =
    configuration.get[String]("urls.manageSubcontractors")

  def manageSubcontractorsUrl(cisId: String): String =
    s"$manageSubcontractorsBaseUrl${urlEncode(cisId)}"

  private lazy val exitSurveyBaseUrl: String =
    configuration.get[Service]("microservice.services.feedback-frontend").baseUrl
  lazy val exitSurveyUrl: String             = s"$exitSurveyBaseUrl/feedback/construction-industry-scheme"
  lazy val cisFeedbackSurveyUrl: String      = s"$exitSurveyBaseUrl/feedback/construction-industry-scheme"

  lazy val hmrcServicesAgentUrl: String = configuration.get[String]("urls.hmrcServicesAgent")
  lazy val hmrcServicesOrgUrl: String   = configuration.get[String]("urls.hmrcServicesOrg")

  lazy val userResearchUrl: String                = configuration.get[String]("urls.userResearchUrl")
  lazy val showUserResearchBannerEnabled: Boolean = configuration.get[Boolean]("features.user-research-banner-enabled")
  lazy val multiTabEnabled: Boolean               = configuration.get[Boolean]("features.multi-tab-enabled")

  lazy val languageTranslationEnabled: Boolean =
    configuration.get[Boolean]("features.welsh-translation")

  def languageMap: Map[String, Lang] = Map(
    "en" -> Lang("en"),
    "cy" -> Lang("cy")
  )

  lazy val timeout: Int   = configuration.get[Int]("timeout-dialog.timeout")
  lazy val countdown: Int = configuration.get[Int]("timeout-dialog.countdown")

  lazy val cacheTtl: Long = configuration.get[Int]("mongodb.timeToLiveInSeconds")

  lazy val earliestTaxPeriodEndDate: String  = configuration.get[String]("earliest-tax-period-end-date")
  lazy val monthlyReturnsTaxStartDay: Int    = configuration.get[Int]("monthlyReturns.date-validation.tax-start-day")
  lazy val monthlyReturnsTaxStartMonth: Int  = configuration.get[Int]("monthlyReturns.date-validation.tax-start-month")
  lazy val monthlyReturnsSupportedYears: Int = configuration.get[Int]("monthlyReturns.date-validation.supported-years")

  lazy val submissionPollTimeoutSeconds: Int         = configuration.get[Int]("submission-poll-timeout-seconds")
  lazy val submissionPollDefaultIntervalSeconds: Int =
    configuration.get[Int]("submission-poll-default-interval-seconds")

  lazy val hmrcOnlineServicesHelpdeskUrl: String = configuration.get[String]("links.hmrc-online-services-helpdesk")
  lazy val payeCisForAgentsOnlineService: String = configuration.get[String]("urls.payeCisForAgentsOnlineService")

  lazy val stubSendingEnabled: Boolean = configuration.get[Boolean]("features.stub-sending-enabled")

  def returnsLandingPageUrl(instanceId: String, contractorName: Option[String]): String =
    val encodedInstanceId = urlEncode(instanceId)
    val queryString       =
      contractorName match {
        case Some(name) => s"?contractorName=${urlEncode(name)}"
        case None       => ""
      }

    s"$cisManageFrontendUrl$returnsLandingPagePath/$encodedInstanceId$queryString"

  def cisContractorFinalValidationHandoffUrl(handoffId: String): String =
    s"$cisContractorFinalValidationUrl/${urlEncode(handoffId)}"

  def authoriseClientRequestUrl(agentCode: String): String =
    s"$portalAccountBaseUrl${authoriseClientRequestPath.replace("{agentCode}", agentCode)}"

  private def urlEncode(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.toString)
}
