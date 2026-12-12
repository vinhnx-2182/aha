package com.aha.wealth.domain.portfolio

import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.DefaultAssetCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** PS1 and PS2 on sample data A and on the edges the spec lists. */
class PortfolioScopeTest {
    private val ledger = PortfolioFixtureA.ledger()

    private fun LedgerAsset.inScope() = ledger.inPortfolio(this)

    private fun asset(id: String) = ledger.assets.first { it.id == id }

    @Test
    fun cashAndRealEstateAreOutsideThePortfolioAndEveryOtherGroupIsIn() {
        assertEquals(
            listOf("vcb-cash", "apartment"),
            ledger.assets.filterNot { it.inScope() }.map { it.id },
        )
        assertEquals(7, ledger.assets.count { it.inScope() })
    }

    @Test
    fun theFlagOfTheGroupDecidesNotItsKindOrItsStatus() {
        val stock = DefaultAssetCategories.byId("stock")!!
        val archivedOn = stock.copy(status = AssetCategoryStatus.ARCHIVED, countsAsInvestment = true)
        val customOff = stock.copy(id = "custom", isDefault = false, name = "Tự tạo", countsAsInvestment = false)
        val inCustom = PortfolioFixtureA.assets.map { if (it.id == "abc") it.copy(categoryId = "custom") else it }

        val archived =
            PortfolioFixtureA.ledger(
                categories =
                    DefaultAssetCategories.all.map {
                        if (it.id ==
                            "stock"
                        ) {
                            archivedOn
                        } else {
                            it
                        }
                    },
            )
        val custom = PortfolioFixtureA.ledger(assets = inCustom, categories = DefaultAssetCategories.all + customOff)

        assertTrue(archived.inPortfolio(archived.assets.first { it.id == "abc" }))
        assertFalse(custom.inPortfolio(custom.assets.first { it.id == "abc" }))
    }

    @Test
    fun anAssetIsCountedFromItsFirstValuationDay() {
        assertFalse(asset("fund-c").countsOn(LocalDate.of(2026, 10, 9)))
        assertEquals(
            setOf(
                "sav-a",
                "sav-b",
                "fund-c",
                "abc",
                "gold",
                "waiting",
            ),
            ledger
                .countedOn(PortfolioFixtureA.q1)
                .map {
                    it.id
                }.toSet(),
        )
    }

    @Test
    fun anAssetStoppedOnDayDIsCountedTheDayBeforeAndNotOnDayD() {
        assertTrue(ledger.countedOn(LocalDate.of(2026, 11, 30)).any { it.id == "sav-b" })
        assertFalse(ledger.countedOn(PortfolioFixtureA.dec1).any { it.id == "sav-b" })
        assertFalse(ledger.countedOn(LocalDate.of(2026, 12, 2)).any { it.id == "sav-b" })
    }

    @Test
    fun anAssetReopenedAfterBeingStoppedCountsAsTrackedFromItsFirstValuation() {
        val reopened =
            PortfolioFixtureA.savingsB.copy(
                status = com.aha.wealth.domain.asset.AssetStatus.TRACKED,
                stoppedAt = null,
            )
        val reopenedLedger =
            PortfolioFixtureA.ledger(
                assets =
                    PortfolioFixtureA.assets.map {
                        if (it.id ==
                            "sav-b"
                        ) {
                            reopened
                        } else {
                            it
                        }
                    },
            )

        assertTrue(reopenedLedger.countedOn(LocalDate.of(2026, 12, 20)).any { it.id == "sav-b" })
    }

    @Test
    fun countedOnKeepsOnlyAssetsInThePortfolio() {
        assertEquals(
            setOf("sav-a", "sav-d", "fund-c", "abc", "gold", "waiting"),
            ledger.countedOn(PortfolioFixtureA.q3).map { it.id }.toSet(),
        )
    }
}
