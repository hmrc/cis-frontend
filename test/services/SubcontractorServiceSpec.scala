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

package services

import base.SpecBase
import models.UserAnswers
import models.requests.GetMonthlyReturnForEditRequest
import models.monthlyreturns.*
import models.submission.SubcontractorType
import org.mockito.ArgumentCaptor
import pages.amend.WhichSubcontractorsToAddPage
import pages.monthlyreturns.{SelectedSubcontractorForFlowPage, SelectedSubcontractorPage}
import play.api.libs.json.Json
import org.mockito.ArgumentMatchers.any
import uk.gov.hmrc.http.HeaderCarrier
import org.mockito.Mockito.*

import java.time.{LocalDate, LocalDateTime}
import scala.concurrent.{ExecutionContext, Future}

class SubcontractorServiceSpec extends SpecBase {

  given hc: HeaderCarrier = HeaderCarrier()
  given ExecutionContext  = ExecutionContext.global

  private val monthlyReturnService = mock(classOf[MonthlyReturnService])
  private val service              = new SubcontractorService(monthlyReturnService)

  "SubcontractorService.verificationPeriodStart" - {

    "returns 6 April of the tax year two years ago (date on/after 6 April)" in {
      // today 2026-01-29 -> two years ago 2024-01-29 which is before 6 April 2024 => taxYear = 2023
      service.verificationPeriodStart(LocalDate.of(2026, 1, 29)) mustBe LocalDate.of(2023, 4, 6)
    }

    "returns 6 April of the tax year two years ago (date after 6 April)" in {
      // today 2026-12-01 -> two years ago 2024-12-01 which is after 6 April 2024 => taxYear = 2024
      service.verificationPeriodStart(LocalDate.of(2026, 12, 1)) mustBe LocalDate.of(2024, 4, 6)
    }
  }

  "SubcontractorService.verificationRequired" - {

    "returns true when not verified" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("N"),
        verificationDate = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
        lastMonthlyReturnDate = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
        verificationPeriodStart = start
      ) mustBe true
    }

    "returns true when verified but verificationDate missing" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("Y"),
        verificationDate = None,
        lastMonthlyReturnDate = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
        verificationPeriodStart = start
      ) mustBe true
    }

    "returns false when verificationDate is within period even if lastMonthlyReturnDate is before period" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("Y"),
        verificationDate = Some(LocalDateTime.of(2024, 4, 6, 0, 0)),
        lastMonthlyReturnDate = Some(LocalDateTime.of(2024, 4, 5, 0, 0)),
        verificationPeriodStart = start
      ) mustBe false
    }

    "returns false when verificationDate is within period and lastMonthlyReturnDate is missing" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("Y"),
        verificationDate = Some(LocalDateTime.of(2024, 6, 1, 0, 0)),
        lastMonthlyReturnDate = None,
        verificationPeriodStart = start
      ) mustBe false
    }

    "returns false when lastMonthlyReturnDate is within period" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("Y"),
        verificationDate = Some(LocalDateTime.of(2020, 1, 1, 0, 0)),
        lastMonthlyReturnDate = Some(LocalDateTime.of(2024, 5, 1, 0, 0)),
        verificationPeriodStart = start
      ) mustBe false
    }

    "returns false when lastMonthlyReturnDate is exactly on the period start" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("Y"),
        verificationDate = Some(LocalDateTime.of(2020, 1, 1, 0, 0)),
        lastMonthlyReturnDate = Some(LocalDateTime.of(2024, 4, 6, 0, 0)),
        verificationPeriodStart = start
      ) mustBe false
    }

    "returns true when both verificationDate and lastMonthlyReturnDate are before period" in {
      val start = LocalDate.of(2024, 4, 6)

      service.verificationRequired(
        verified = Some("Y"),
        verificationDate = Some(LocalDateTime.of(2024, 4, 5, 0, 0)),
        lastMonthlyReturnDate = Some(LocalDateTime.of(2024, 4, 5, 0, 0)),
        verificationPeriodStart = start
      ) mustBe true
    }
  }

  "SubcontractorService.buildSelectSubcontractorPage" - {

    "preselects last-month subcontractors and sets verificationRequired Yes/No" in {
      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(
            id = 1L,
            ref = Some(1001L),
            verified = Some("N"),
            verificationDate = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
            lastMrDate = Some(LocalDateTime.of(2025, 1, 1, 0, 0)),
            verificationNumber = Some("123456"),
            taxTreatment = Some("net")
          ),
          mkSubcontractor(
            id = 2L,
            ref = Some(2002L),
            verified = Some("Y"),
            verificationDate = Some(LocalDateTime.of(2024, 6, 1, 0, 0)),
            lastMrDate = None,
            verificationNumber = Some("123457"),
            taxTreatment = Some("gross")
          )
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = None,
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.initiallySelectedIds mustBe Seq(1)

        val byId = model.subcontractors.map(vm => vm.id -> vm).toMap
        byId(1).verificationRequired mustBe true
        byId(2).verificationRequired mustBe false

        byId(1).verificationNumber mustBe None
        byId(1).taxTreatment mustBe None

        byId(2).verificationNumber mustBe Some("123457")
        byId(2).taxTreatment mustBe Some("monthlyreturns.selectSubcontractors.taxTreatment.gross")
      }
    }

    "sorts subcontractors A-Z, case-insensitively, by surname for individuals and shows the middle name" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkNameSubcontractor(Some("company"), tradingName = Some("Cobalt Construction")).copy(subcontractorId = 1L),
          mkNameSubcontractor(Some("soletrader"), Some("Blake"), Some("Smith"), secondName = Some("Lee"))
            .copy(subcontractorId = 2L),
          mkNameSubcontractor(Some("soletrader"), Some("Alex"), Some("Anderson")).copy(subcontractorId = 3L),
          mkNameSubcontractor(Some("company"), tradingName = Some("de Silva Ltd")).copy(subcontractorId = 4L)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = None,
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.subcontractors.map(_.name) mustBe
          Seq("Anderson, Alex", "Cobalt Construction", "de Silva Ltd", "Smith, Blake")
        model.subcontractors.map(_.id) mustBe Seq(3, 1, 4, 2)
      }
    }

    "uses ids from UserAnswers when defaultSelection is None and selectedSubcontractors is non-empty" in {
      val response = mkResponse(
        items = Seq(mkItem(2002L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = None, verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val ua = UserAnswers(
        id = "id",
        data = Json.obj(
          "subcontractors" -> Json.obj(
            "0" -> Json.toJson(
              SelectedSubcontractor(
                id = 1L,
                name = "Subbie 1",
                totalPaymentsMade = None,
                costOfMaterials = None,
                totalTaxDeducted = None
              )
            )
          )
        )
      )

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = None,
          userAnswers = Some(ua),
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        // Sub 2 was included last month, but the saved UserAnswers contain sub 1,
        // so the `case None if selectedSubcontractors.nonEmpty` branch fires and
        // returns sub 1's id rather than the last-month selection.
        model.initiallySelectedIds mustBe Seq(1)
      }
    }

    "preselects all subcontractors when defaultSelection is Some(true)" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = Some(true),
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.initiallySelectedIds mustBe Seq(1, 2)
      }
    }

    "maps taxTreatment 'net' to 'Standard rate' when verification is not required" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkSubcontractor(
            id = 1L,
            ref = Some(1001L),
            verified = Some("Y"),
            verificationDate = Some(LocalDateTime.of(2024, 6, 1, 0, 0)),
            lastMrDate = None,
            verificationNumber = Some("VN001"),
            taxTreatment = Some("net")
          )
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = None,
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.subcontractors.head.taxTreatment mustBe Some("monthlyreturns.selectSubcontractors.taxTreatment.standard")
      }
    }

    "maps taxTreatment 'unmatched' to 'Higher rate' when verification is not required" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkSubcontractor(
            id = 1L,
            ref = Some(1001L),
            verified = Some("Y"),
            verificationDate = Some(LocalDateTime.of(2024, 6, 1, 0, 0)),
            lastMrDate = None,
            verificationNumber = Some("VN001"),
            taxTreatment = Some("unmatched")
          )
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = None,
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.subcontractors.head.taxTreatment mustBe Some("monthlyreturns.selectSubcontractors.taxTreatment.higher")
      }
    }

    "preselects no subcontractors when defaultSelection is Some(false)" in {
      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = Some(false),
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.initiallySelectedIds mustBe Seq.empty
      }
    }

    "always retrieves the standard return even when AmendmentDetailsPage is present" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers.setOrException(
        pages.amend.AmendmentDetailsPage,
        models.amend.AmendmentDetails(
          instanceId = "1",
          taxYear = 2026,
          taxMonth = 1,
          contractorName = "Test Contractor",
          originalReturnType = models.ReturnType.MonthlyAmendedStandardReturn,
          acceptedTime = None
        )
      )

      val modelF =
        service.buildSelectSubcontractorPage(
          cisId = "1",
          taxMonth = 1,
          taxYear = 2026,
          defaultSelection = None,
          userAnswers = Some(ua),
          today = LocalDate.of(2026, 1, 29)
        )

      whenReady(modelF) { model =>
        model.subcontractors.map(_.id) mustBe Seq(1)
      }
    }
  }

  "SubcontractorService.resolveSubcontractorName" - {

    val soleTrader  = Some(SubcontractorType.SoleTrader.value)
    val company     = Some(SubcontractorType.Company.value)
    val trust       = Some(SubcontractorType.Trust.value)
    val partnership = Some(SubcontractorType.Partnership.value)

    "returns 'surname, firstName' for a sole trader with all names" in {
      val sub = mkNameSubcontractor(
        subcontractorType = soleTrader,
        firstName = Some("John"),
        secondName = Some("Michael"),
        surname = Some("Smith")
      )
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Smith, John"
    }

    "returns surname for a sole trader with only surname" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader, surname = Some("Smith"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Smith"
    }

    "returns tradingName for a sole trader with only trading name" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader, tradingName = Some("Smith Builders"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Smith Builders"
    }

    "returns tradingName for a company" in {
      val sub = mkNameSubcontractor(subcontractorType = company, tradingName = Some("Acme Construction"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Acme Construction"
    }

    "returns tradingName for a trust" in {
      val sub = mkNameSubcontractor(subcontractorType = trust, tradingName = Some("Big Trust"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Big Trust"
    }

    "returns partnershipTradingName for a partnership" in {
      val sub = mkNameSubcontractor(
        subcontractorType = partnership,
        partnershipTradingName = Some("Partner Co"),
        tradingName = Some("Trading Co")
      )
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Partner Co"
    }

    "returns tradingName for a partnership when only trading name is provided" in {
      val sub = mkNameSubcontractor(subcontractorType = partnership, tradingName = Some("Trading Co"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Trading Co"
    }

    "returns 'No name provided' when all name fields are null" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader)
      SubcontractorService.resolveSubcontractorName(sub) mustBe "No name provided"
    }

    "returns 'No name provided' when subcontractorType is missing" in {
      val sub = mkNameSubcontractor(tradingName = Some("Should not matter"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "No name provided"
    }

    "returns 'No name provided' for a company with no trading name" in {
      val sub = mkNameSubcontractor(subcontractorType = company)
      SubcontractorService.resolveSubcontractorName(sub) mustBe "No name provided"
    }

    "returns 'No name provided' for an unknown subcontractor type" in {
      val sub = mkNameSubcontractor(subcontractorType = Some("unknown"), tradingName = Some("Something"))
      SubcontractorService.resolveSubcontractorName(sub) mustBe "No name provided"
    }

    "trims whitespace from name fields" in {
      val sub = mkNameSubcontractor(
        subcontractorType = soleTrader,
        firstName = Some("  John  "),
        secondName = Some("  Michael  "),
        surname = Some("  Smith  ")
      )
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Smith, John"
    }

    "treats blank strings as absent" in {
      val sub = mkNameSubcontractor(
        subcontractorType = soleTrader,
        firstName = Some(""),
        surname = Some("  "),
        tradingName = Some("Fallback")
      )
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Fallback"
    }

    "omits a blank middle name from a sole trader display name" in {
      val sub = mkNameSubcontractor(
        subcontractorType = soleTrader,
        firstName = Some("Alex"),
        secondName = Some("  "),
        surname = Some("Smith")
      )
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Smith, Alex"
    }

    "returns surname only when a sole trader has a middle name but no first name" in {
      val sub = mkNameSubcontractor(
        subcontractorType = soleTrader,
        secondName = Some("Jordan"),
        surname = Some("Smith")
      )
      SubcontractorService.resolveSubcontractorName(sub) mustBe "Smith"
    }
  }

  "SubcontractorService.buildAmendWhichSubcontractorsPage" - {

    "returns subcontractors with resolved names and pre-selects those in monthlyReturnItems" in {
      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None)
            .copy(
              subcontractorType = Some(SubcontractorType.SoleTrader.value),
              firstName = Some("John"),
              surname = Some("Smith")
            ),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
            .copy(subcontractorType = Some(SubcontractorType.Company.value), tradingName = Some("Acme Ltd"))
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026
      )

      whenReady(modelF) { model =>
        model.subcontractors.map(_.name) mustBe Seq("Smith, John", "Acme Ltd")
        model.subcontractors.map(_.id) mustBe Seq("1", "2")
        model.preSelectedIds mustBe Set("1")
        model.status mustBe Some("STARTED")
      }
    }

    "uses user answers selection when WhichSubcontractorsToAddPage is already set" in {
      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers
        .set(WhichSubcontractorsToAddPage, Set("2"))
        .success
        .value

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026,
        userAnswers = Some(ua)
      )

      whenReady(modelF) { model =>
        model.preSelectedIds mustBe Set("2")
        model.status mustBe Some("STARTED")
      }
    }

    "pre-selects a listed subcontractor using the item's own subcontractorId when the resource reference does not match" in {
      val response = mkResponse(
        items = Seq(mkItem(9999L).copy(subcontractorId = Some(2L)), mkItem(8888L).copy(subcontractorId = Some(77L))),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      whenReady(service.buildAmendWhichSubcontractorsPage(cisId = "1", taxMonth = 1, taxYear = 2026)) { model =>
        // id 77 is on an item but not in the subcontractor list, so it cannot be a checkbox
        model.preSelectedIds mustBe Set("2")
      }
    }

    "does not pre-select a subcontractor without a resource reference for an item without one" in {
      val response = mkResponse(
        items = Seq(mkItem(1L).copy(itemResourceReference = None)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = None, verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      whenReady(service.buildAmendWhichSubcontractorsPage(cisId = "1", taxMonth = 1, taxYear = 2026)) { model =>
        model.preSelectedIds mustBe Set.empty
      }
    }

    "pre-selects none when no subcontractors match monthlyReturnItems" in {
      val response = mkResponse(
        items = Seq(mkItem(9999L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026
      )

      whenReady(modelF) { model =>
        model.preSelectedIds mustBe Set.empty
        model.status mustBe Some("STARTED")
      }
    }

    "retrieves the standard return when isAmendment is false" in {
      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026,
        isAmendment = false
      )

      whenReady(modelF) { model =>
        model.preSelectedIds mustBe Set("1")
        model.status mustBe Some("STARTED")
      }
    }

    "uses the scoped selection without reading legacy or other journey answers" in {
      val id      = "flow-1"
      val otherId = "flow-2"

      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 3L, ref = Some(3003L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers
        .setOrException(WhichSubcontractorsToAddPage, Set("1"))
        .setOrException(WhichSubcontractorsToAddPage(id), Set("2"))
        .setOrException(WhichSubcontractorsToAddPage(otherId), Set("3"))

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026,
        userAnswers = Some(ua),
        isAmendment = true,
        id = id
      )

      whenReady(modelF) { model =>
        model.preSelectedIds mustBe Set("2")
        model.status mustBe Some("STARTED")
      }
    }

    "uses monthly return items when the scoped selection is missing" in {
      val id      = "flow-1"
      val otherId = "flow-2"

      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(
            id = 1L,
            ref = Some(1001L),
            verified = Some("N"),
            verificationDate = None,
            lastMrDate = None
          ),
          mkSubcontractor(
            id = 2L,
            ref = Some(2002L),
            verified = Some("N"),
            verificationDate = None,
            lastMrDate = None
          )
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers
        .setOrException(WhichSubcontractorsToAddPage, Set("2"))
        .setOrException(WhichSubcontractorsToAddPage(otherId), Set("2"))

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026,
        userAnswers = Some(ua),
        isAmendment = true,
        id = id
      )

      whenReady(modelF) { model =>
        model.preSelectedIds mustBe Set("1")
        model.status mustBe Some("STARTED")
      }
    }

    "preserves an explicitly empty scoped selection" in {
      val id = "flow-1"

      val response = mkResponse(
        items = Seq(mkItem(1001L)),
        subs = Seq(
          mkSubcontractor(
            id = 1L,
            ref = Some(1001L),
            verified = Some("N"),
            verificationDate = None,
            lastMrDate = None
          )
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(any[GetMonthlyReturnForEditRequest])(
          any[HeaderCarrier]
        )
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers
        .setOrException(WhichSubcontractorsToAddPage, Set("1"))
        .setOrException(WhichSubcontractorsToAddPage(id), Set.empty[String])

      val modelF = service.buildAmendWhichSubcontractorsPage(
        cisId = "1",
        taxMonth = 1,
        taxYear = 2026,
        userAnswers = Some(ua),
        isAmendment = true,
        id = id
      )

      whenReady(modelF) { model =>
        model.preSelectedIds mustBe Set.empty[String]
        model.status mustBe Some("STARTED")
      }
    }
  }

  "SubcontractorService.getSelectedSubcontractorsForFinalValidation" - {

    "returns only selected subcontractors for a standard return" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers
        .setOrException(pages.monthlyreturns.ReturnTypePage, models.ReturnType.MonthlyStandardReturn)
        .setOrException(
          SelectedSubcontractorPage(1),
          SelectedSubcontractor(2L, "Subbie 2", None, None, None)
        )

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, ua)

      whenReady(selectedF) { subcontractors =>
        subcontractors.map(_.subcontractorId) mustBe Seq(2L)
      }
    }

    "returns only selected subcontractors for an amended standard return" in {
      val response = mkResponse(
        items = Seq.empty,
        subs = Seq(
          mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
          mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None)
        )
      )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val ua = emptyUserAnswers
        .setOrException(pages.monthlyreturns.ReturnTypePage, models.ReturnType.MonthlyAmendedStandardReturn)
        .setOrException(
          SelectedSubcontractorPage(1),
          SelectedSubcontractor(1L, "Subbie 1", None, None, None)
        )

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, ua)

      whenReady(selectedF) { subcontractors =>
        subcontractors.map(_.subcontractorId) mustBe Seq(1L)
      }
    }
  }

  // Multi-tab
  "SubcontractorService.getSelectedSubcontractorsForFinalValidation with ID" - {

    val id      = "11111111-1111-1111-1111-111111111111"
    val otherId = "22222222-2222-2222-2222-222222222222"

    val ua = emptyUserAnswers
      .setOrException(
        pages.monthlyreturns.ReturnTypePage,
        models.ReturnType.MonthlyAmendedStandardReturn
      )
      .setOrException(
        SelectedSubcontractorPage(1),
        SelectedSubcontractor(1L, "Subbie 1", None, None, None)
      )
      .setOrException(
        pages.monthlyreturns.ReturnTypePage(id),
        models.ReturnType.MonthlyStandardReturn
      )
      .setOrException(
        SelectedSubcontractorForFlowPage(id, 1),
        SelectedSubcontractor(2L, "Subbie 2", None, None, None)
      )
      .setOrException(
        pages.monthlyreturns.ReturnTypePage(otherId),
        models.ReturnType.MonthlyStandardReturn
      )
      .setOrException(
        SelectedSubcontractorForFlowPage(otherId, 1),
        SelectedSubcontractor(3L, "Subbie 3", None, None, None)
      )

    val response = mkResponse(
      items = Seq.empty,
      subs = Seq(
        mkSubcontractor(id = 1L, ref = Some(1001L), verified = Some("N"), verificationDate = None, lastMrDate = None),
        mkSubcontractor(id = 2L, ref = Some(2002L), verified = Some("N"), verificationDate = None, lastMrDate = None),
        mkSubcontractor(id = 3L, ref = Some(3003L), verified = Some("N"), verificationDate = None, lastMrDate = None)
      )
    )

    "returns only selected subcontractors under the requested ID for a standard return" in {
      val monthlyReturnService = mock(classOf[MonthlyReturnService])
      val service              = new SubcontractorService(monthlyReturnService)

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, ua, id)

      whenReady(selectedF) { subcontractors =>
        subcontractors mustBe Seq(response.subcontractors(1))

        val requestCaptor =
          ArgumentCaptor.forClass(classOf[GetMonthlyReturnForEditRequest])

        verify(monthlyReturnService)
          .retrieveMonthlyReturnForEditDetails(
            requestCaptor.capture()
          )(any[HeaderCarrier])

        requestCaptor.getValue mustBe
          GetMonthlyReturnForEditRequest("1", 1, 2026, false)
      }
    }

    "returns only selected subcontractors under the requested ID for an amended standard return" in {
      val monthlyReturnService = mock(classOf[MonthlyReturnService])
      val service              = new SubcontractorService(monthlyReturnService)

      val answers = ua
        .setOrException(
          pages.monthlyreturns.ReturnTypePage,
          models.ReturnType.MonthlyStandardReturn
        )
        .setOrException(
          pages.monthlyreturns.ReturnTypePage(id),
          models.ReturnType.MonthlyAmendedStandardReturn
        )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, answers, id)

      whenReady(selectedF) { subcontractors =>
        subcontractors mustBe Seq(response.subcontractors(1))

        val requestCaptor =
          ArgumentCaptor.forClass(classOf[GetMonthlyReturnForEditRequest])

        verify(monthlyReturnService)
          .retrieveMonthlyReturnForEditDetails(
            requestCaptor.capture()
          )(any[HeaderCarrier])

        requestCaptor.getValue mustBe
          GetMonthlyReturnForEditRequest("1", 1, 2026, true)
      }
    }

    "fails when selected subcontractors are missing under the requested ID" in {
      val monthlyReturnService = mock(classOf[MonthlyReturnService])
      val service              = new SubcontractorService(monthlyReturnService)

      val answers = ua
        .remove(SelectedSubcontractorPage.all(id))
        .get

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, answers, id)

      whenReady(selectedF.failed) { exception =>
        exception mustBe a[IllegalStateException]

        exception.getMessage mustBe
          "SelectedSubcontractorPage is missing from user answers"

        verifyNoInteractions(monthlyReturnService)
      }
    }

    "fails when ReturnTypePage is missing under the requested ID" in {
      val monthlyReturnService = mock(classOf[MonthlyReturnService])
      val service              = new SubcontractorService(monthlyReturnService)

      val answers = ua
        .remove(pages.monthlyreturns.ReturnTypePage(id))
        .get

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, answers, id)

      whenReady(selectedF.failed) { exception =>
        exception mustBe a[IllegalStateException]

        exception.getMessage mustBe
          "ReturnTypePage is missing when loading subcontractors for Final Validation"

        verifyNoInteractions(monthlyReturnService)
      }
    }

    "fails when a selected subcontractor under the requested ID cannot be loaded" in {
      val monthlyReturnService = mock(classOf[MonthlyReturnService])
      val service              = new SubcontractorService(monthlyReturnService)

      val answers = ua
        .setOrException(
          SelectedSubcontractorForFlowPage(id, 1),
          SelectedSubcontractor(999L, "Missing Subbie", None, None, None)
        )

      when(
        monthlyReturnService.retrieveMonthlyReturnForEditDetails(
          any[GetMonthlyReturnForEditRequest]
        )(any[HeaderCarrier])
      ).thenReturn(Future.successful(response))

      val selectedF =
        service.getSelectedSubcontractorsForFinalValidation("1", 1, 2026, answers, id)

      whenReady(selectedF.failed) { exception =>
        exception mustBe a[IllegalStateException]

        exception.getMessage mustBe
          "Unable to load selected subcontractors for Final Validation: 999"
      }
    }
  }

  "SubcontractorService.resolveIndividualName" - {

    val soleTrader = Some(SubcontractorType.SoleTrader.value)
    val company    = Some(SubcontractorType.Company.value)

    "returns 'Surname, First' for a sole trader with a middle name" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader, firstName = Some("John"), surname = Some("Smith"))
      SubcontractorService.resolveIndividualName(sub) mustBe Some("Smith, John")
    }

    "returns only the surname when there are no other names" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader, surname = Some("Smith"))
      SubcontractorService.resolveIndividualName(sub) mustBe Some("Smith")
    }

    "trims names and ignores blank first" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader, firstName = Some("  "), surname = Some("  Smith  "))
      SubcontractorService.resolveIndividualName(sub) mustBe Some("Smith")
    }

    "returns None for a sole trader with no surname" in {
      val sub = mkNameSubcontractor(subcontractorType = soleTrader, firstName = Some("John"))
      SubcontractorService.resolveIndividualName(sub) mustBe None
    }

    "returns None for a company even when a surname is present" in {
      val sub = mkNameSubcontractor(subcontractorType = company, surname = Some("Smith"), tradingName = Some("Acme"))
      SubcontractorService.resolveIndividualName(sub) mustBe None
    }

    "returns None when subcontractorType is missing" in {
      SubcontractorService.resolveIndividualName(mkNameSubcontractor(surname = Some("Smith"))) mustBe None
    }
  }

  "SubcontractorService.resolveDisplayName" - {

    "formats a sole trader as 'Surname, First'" in {
      val sub = mkNameSubcontractor(
        subcontractorType = Some(SubcontractorType.SoleTrader.value),
        firstName = Some("John"),
        surname = Some("Smith")
      )
      SubcontractorService.resolveDisplayName(sub) mustBe Some("Smith, John")
    }

    "falls back to the backend displayName when a sole trader has no surname" in {
      val sub = mkNameSubcontractor(subcontractorType = Some(SubcontractorType.SoleTrader.value))
      SubcontractorService.resolveDisplayName(sub) mustBe Some("First-name-and-Surname")
    }

    "uses the backend displayName for a company" in {
      val sub = mkNameSubcontractor(subcontractorType = Some(SubcontractorType.Company.value), surname = Some("Smith"))
      SubcontractorService.resolveDisplayName(sub) mustBe Some("First-name-and-Surname")
    }
  }

  private def mkNameSubcontractor(
    subcontractorType: Option[String] = None,
    firstName: Option[String] = None,
    surname: Option[String] = None,
    tradingName: Option[String] = None,
    partnershipTradingName: Option[String] = None,
    secondName: Option[String] = None
  ): Subcontractor =
    mkSubcontractor(id = 1L, ref = None, verified = None, verificationDate = None, lastMrDate = None)
      .copy(
        subcontractorType = subcontractorType,
        firstName = firstName,
        secondName = secondName,
        surname = surname,
        tradingName = tradingName,
        partnershipTradingName = partnershipTradingName
      )

  private def mkResponse(items: Seq[MonthlyReturnItem], subs: Seq[Subcontractor]) =
    GetAllMonthlyReturnDetailsResponse(
      scheme = Seq.empty,
      monthlyReturn = Seq(
        MonthlyReturn(monthlyReturnId = 101, taxYear = 2026, taxMonth = 1, status = Some("STARTED"))
      ),
      subcontractors = subs,
      monthlyReturnItems = items,
      submission = Seq.empty
    )

  private def mkItem(ref: Long): MonthlyReturnItem =
    MonthlyReturnItem(
      monthlyReturnId = 1L,
      monthlyReturnItemId = ref,
      totalPayments = None,
      costOfMaterials = None,
      totalDeducted = None,
      unmatchedTaxRateIndicator = None,
      subcontractorId = None,
      subcontractorName = None,
      verificationNumber = None,
      itemResourceReference = Some(ref)
    )

  private def mkSubcontractor(
    id: Long,
    ref: Option[Long],
    verified: Option[String],
    verificationDate: Option[LocalDateTime],
    lastMrDate: Option[LocalDateTime],
    verificationNumber: Option[String] = None,
    taxTreatment: Option[String] = None
  ): Subcontractor =
    Subcontractor(
      subcontractorId = id,
      utr = None,
      pageVisited = None,
      partnerUtr = None,
      crn = None,
      firstName = None,
      nino = None,
      secondName = None,
      surname = None,
      partnershipTradingName = None,
      tradingName = Some(s"Subbie $id"),
      subcontractorType = None,
      addressLine1 = None,
      addressLine2 = None,
      addressLine3 = None,
      addressLine4 = None,
      country = None,
      postCode = None,
      emailAddress = None,
      phoneNumber = None,
      mobilePhoneNumber = None,
      worksReferenceNumber = None,
      createDate = None,
      lastUpdate = None,
      subbieResourceRef = ref,
      matched = None,
      autoVerified = None,
      verified = verified,
      verificationNumber = verificationNumber,
      taxTreatment = taxTreatment,
      verificationDate = verificationDate,
      version = None,
      updatedTaxTreatment = None,
      lastMonthlyReturnDate = lastMrDate,
      pendingVerifications = None,
      displayName = Some("First-name-and-Surname")
    )
}
