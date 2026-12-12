package com.aha.wealth.domain.asset

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateCategoryUseCaseTest {
    private val crypto = customCategory("c1", "Tiền điện tử", ValuationMethod.QUANTITY_PRICE)
    private val insurance = customCategory("c2", "Bảo hiểm", sortOrder = 101)
    private val car = customCategory("c3", "Xe", status = AssetCategoryStatus.ARCHIVED, sortOrder = 102)

    private fun repository() = InMemoryAssetCategoryRepository(DefaultAssetCategories.all + crypto + insurance + car)

    private fun update(repository: AssetCategoryRepository) = UpdateCategoryUseCase(repository, fixedAssetClock)

    @Test
    fun theNameAndDefaultMethodChangeAndNothingElse() =
        runTest {
            val repository = repository()

            val result = update(repository)("c1", CategoryInput("  Crypto ", ValuationMethod.TOTAL_VALUE))

            assertEquals(CategoryResult.Saved("c1"), result)
            assertEquals(
                crypto.copy(name = "Crypto", defaultMethod = ValuationMethod.TOTAL_VALUE, updatedAt = testNow),
                repository.get("c1"),
            )
        }

    @Test
    fun theOwnerCanTakeAGroupOutOfTheInvestedMoney() =
        runTest {
            val repository = repository()

            update(repository)("c1", CategoryInput("Crypto", ValuationMethod.TOTAL_VALUE, countsAsInvestment = false))

            assertEquals(false, repository.get("c1")?.countsAsInvestment)
        }

    @Test
    fun aGroupMayKeepItsOwnNameInAnotherCase() =
        runTest {
            val repository = repository()

            val result = update(repository)("c1", CategoryInput("TIỀN ĐIỆN TỬ", ValuationMethod.QUANTITY_PRICE))

            assertEquals(CategoryResult.Saved("c1"), result)
            assertEquals("TIỀN ĐIỆN TỬ", repository.get("c1")?.name)
        }

    @Test
    fun anotherGroupsNameIsRefusedAndNothingChanges() =
        runTest {
            val repository = repository()
            val update = update(repository)

            assertEquals(
                CategoryResult.Invalid(CategoryError.NameTaken),
                update("c1", CategoryInput("bảo hiểm", ValuationMethod.QUANTITY_PRICE)),
            )
            assertEquals(
                CategoryResult.Invalid(CategoryError.NameTaken),
                update("c1", CategoryInput("Vàng", ValuationMethod.QUANTITY_PRICE)),
            )
            assertEquals(
                CategoryResult.Invalid(CategoryError.NameArchived("c3", "Xe")),
                update("c1", CategoryInput("xe", ValuationMethod.QUANTITY_PRICE)),
            )
            assertEquals(crypto, repository.get("c1"))
        }

    @Test
    fun theLengthRulesStillApply() =
        runTest {
            val update = update(repository())

            assertEquals(
                CategoryResult.Invalid(CategoryError.NameEmpty),
                update("c1", CategoryInput("  ", ValuationMethod.QUANTITY_PRICE)),
            )
            assertEquals(
                CategoryResult.Invalid(CategoryError.NameTooLong),
                update("c1", CategoryInput("a".repeat(31), ValuationMethod.QUANTITY_PRICE)),
            )
        }

    @Test
    fun aDefaultGroupTakesOnlyTheInvestmentSwitchAndKeepsItsNameAndMethod() =
        runTest {
            val repository = repository()

            val result =
                update(repository)(
                    "real_estate",
                    CategoryInput("Nhà đất", ValuationMethod.QUANTITY_PRICE, countsAsInvestment = true),
                )

            assertEquals(CategoryResult.Saved("real_estate"), result)
            assertEquals(
                defaultCategory("real_estate").copy(countsAsInvestment = true, updatedAt = testNow),
                repository.get("real_estate"),
            )
        }

    @Test
    fun aDefaultGroupWithAnEmptyNameIsStillSavedForItsSwitch() =
        runTest {
            val repository = repository()

            val result = update(repository)("cash", CategoryInput("", ValuationMethod.TOTAL_VALUE, true))

            assertEquals(CategoryResult.Saved("cash"), result)
            assertEquals(true, repository.get("cash")?.countsAsInvestment)
            assertEquals(null, repository.get("cash")?.name)
        }

    @Test
    fun aMissingGroupIsNotFound() =
        runTest {
            val repository = repository()
            val update = update(repository)

            assertEquals(
                CategoryResult.Invalid(CategoryError.NotFound),
                update("missing", CategoryInput("Crypto", ValuationMethod.QUANTITY_PRICE)),
            )
            assertEquals(defaultCategory("gold"), repository.get("gold"))
        }
}
