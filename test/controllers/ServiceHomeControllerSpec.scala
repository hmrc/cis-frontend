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

package controllers

import base.SpecBase
import models.monthlyreturns.CisTaxpayer
import models.requests.IdentifierRequest
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import pages.monthlyreturns.CisIdPage
import play.api.inject.bind
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.CisTaxpayerService

import scala.concurrent.Future

class ServiceHomeControllerSpec extends SpecBase with MockitoSugar {

  private val cisId      = "100"
  private val otherCisId = "200"

  private val taxpayer = CisTaxpayer(
    uniqueId = cisId,
    taxOfficeNumber = "123",
    taxOfficeRef = "AB456",
    aoDistrict = None,
    aoPayType = None,
    aoCheckCode = None,
    aoReference = None,
    validBusinessAddr = None,
    correlation = None,
    ggAgentId = None,
    employerName1 = None,
    employerName2 = None,
    agentOwnRef = None,
    schemeName = None,
    utr = None,
    enrolledSig = None
  )

  private def serviceReturning(result: Future[Option[CisTaxpayer]]): CisTaxpayerService = {
    val service = mock[CisTaxpayerService]
    when(service.findForAgent(any[String]())(using any[IdentifierRequest[?]]())).thenReturn(result)
    service
  }

  "ServiceHomeController" - {

    "must redirect an organisation user to the organisation CIS account" in {

      val application =
        applicationBuilder(
          userAnswers = None,
          isAgent = false
        ).build()

      running(application) {

        val request =
          FakeRequest(GET, routes.ServiceHomeController.onPageLoad().url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          applicationConfig.constructionIndustryOrgAccountUrl
      }
    }

    "must redirect an agent to the agent CIS account with the CIS id" in {

      val application =
        applicationBuilder(
          userAnswers = Some(userAnswersWithCisId),
          isAgent = true
        ).build()

      running(application) {

        val request =
          FakeRequest(GET, routes.ServiceHomeController.onPageLoad().url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual
          s"${applicationConfig.constructionIndustryAgentAccountUrl}1"
      }
    }

    "must redirect an agent to the client list when the CIS id is unavailable" in {

      val application =
        applicationBuilder(
          userAnswers = None,
          isAgent = true
        ).build()

      running(application) {

        val request =
          FakeRequest(GET, routes.ServiceHomeController.onPageLoad().url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual applicationConfig.agentClientListUrl
      }
    }

    "must redirect an agent to the client list instead of the shared CIS id when multi-tab is enabled" in {

      val application =
        applicationBuilder(userAnswers = Some(userAnswersWithCisId), isAgent = true)
          .configure("features.multi-tab-enabled" -> true)
          .build()

      running(application) {

        val request = FakeRequest(GET, routes.ServiceHomeController.onPageLoad().url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual applicationConfig.agentClientListUrl
      }
    }

    "must redirect an organisation to the organisation CIS account when a CIS id is supplied" in {

      val application = applicationBuilder(userAnswers = None, isAgent = false).build()

      running(application) {

        val request = FakeRequest(GET, routes.ServiceHomeController.onPageLoad(Some(cisId)).url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual applicationConfig.constructionIndustryOrgAccountUrl
      }
    }

    Seq(true, false).foreach { multiTabEnabled =>
      s"when multi-tab enabled is $multiTabEnabled" - {

        "must redirect an agent to the explicitly supplied client instead of the shared client" in {

          val answers = emptyUserAnswers.set(CisIdPage, otherCisId).success.value

          val application =
            applicationBuilder(userAnswers = Some(answers), isAgent = true)
              .configure("features.multi-tab-enabled" -> multiTabEnabled)
              .overrides(bind[CisTaxpayerService].toInstance(serviceReturning(Future.successful(Some(taxpayer)))))
              .build()

          running(application) {

            val request = FakeRequest(GET, routes.ServiceHomeController.onPageLoad(Some(cisId)).url)

            val result = route(application, request).value

            status(result) mustEqual SEE_OTHER
            redirectLocation(result).value mustEqual
              s"${applicationConfig.constructionIndustryAgentAccountUrl}$cisId"
          }
        }
      }
    }

    "must redirect an agent to the client list when the supplied CIS id is not authorised" in {

      val application =
        applicationBuilder(userAnswers = None, isAgent = true)
          .overrides(bind[CisTaxpayerService].toInstance(serviceReturning(Future.successful(None))))
          .build()

      running(application) {

        val request = FakeRequest(GET, routes.ServiceHomeController.onPageLoad(Some(cisId)).url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual applicationConfig.agentClientListUrl
      }
    }

    "must redirect an agent to the client list when resolving the supplied CIS id fails" in {

      val application =
        applicationBuilder(userAnswers = None, isAgent = true)
          .overrides(
            bind[CisTaxpayerService].toInstance(serviceReturning(Future.failed(new RuntimeException("backend down"))))
          )
          .build()

      running(application) {

        val request = FakeRequest(GET, routes.ServiceHomeController.onPageLoad(Some(cisId)).url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual applicationConfig.agentClientListUrl
      }
    }

    "must redirect an agent to the client list when the supplied CIS id is blank" in {

      val application = applicationBuilder(userAnswers = None, isAgent = true).build()

      running(application) {

        val request = FakeRequest(GET, routes.ServiceHomeController.onPageLoad(Some(" ")).url)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual applicationConfig.agentClientListUrl
      }
    }
  }
}
