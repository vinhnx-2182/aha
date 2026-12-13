package com.aha.wealth.presentation.asset.category.form

import androidx.lifecycle.SavedStateHandle
import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.IdGenerator
import com.aha.wealth.core.navigation.CategoryRoutes
import com.aha.wealth.domain.asset.ArchiveCategoryUseCase
import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.AssetStatus
import com.aha.wealth.domain.asset.CategoryError
import com.aha.wealth.domain.asset.CreateCategoryUseCase
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.DeleteCategoryUseCase
import com.aha.wealth.domain.asset.InMemoryAssetCategoryRepository
import com.aha.wealth.domain.asset.InMemoryAssetRepository
import com.aha.wealth.domain.asset.RestoreCategoryUseCase
import com.aha.wealth.domain.asset.UpdateCategoryUseCase
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.asset.customCategory
import com.aha.wealth.domain.asset.defaultCategory
import com.aha.wealth.domain.asset.storedAsset
import com.aha.wealth.domain.transaction.sampleValuation
import com.aha.wealth.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.math.BigDecimal

class CategoryFormViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock =
        object : Clock {
            override fun nowMillis() = 100L
        }
    private val ids =
        object : IdGenerator {
            override fun newId() = "id-new"
        }

    private fun viewModel(
        repository: InMemoryAssetCategoryRepository = InMemoryAssetCategoryRepository(),
        editingId: String? = null,
        assets: InMemoryAssetRepository = InMemoryAssetRepository(),
    ) = CategoryFormViewModel(
        SavedStateHandle(listOfNotNull(editingId?.let { CategoryRoutes.ARG_ID to it }).toMap()),
        CreateCategoryUseCase(repository, ids, clock),
        UpdateCategoryUseCase(repository, clock),
        CategoryLifecycle(
            ArchiveCategoryUseCase(repository, clock),
            RestoreCategoryUseCase(repository, clock),
            DeleteCategoryUseCase(repository),
        ),
        repository,
        assets,
    )

    private fun withAssets(vararg statuses: AssetStatus) =
        InMemoryAssetCategoryRepository(
            DefaultAssetCategories.all + crypto,
            statuses.mapIndexed { i, status -> storedAsset("a$i", "a$i", status = status).copy(categoryId = "c1") },
        )

    private val crypto = customCategory("c1", "Tiền điện tử", ValuationMethod.QUANTITY_PRICE)

    private val CategoryFormViewModel.state get() = uiState.value

    @Test
    fun aNewGroupStartsEmptyWithTotalValueAndNoChanges() {
        val state = viewModel().state

        assertEquals("", state.name)
        assertEquals(ValuationMethod.TOTAL_VALUE, state.method)
        assertEquals(0, state.nameCount)
        assertFalse(state.isEditing)
        assertFalse(state.hasChanges)
    }

    @Test
    fun savingStoresTheGroupWithTheChosenMethodAndGivesItsId() {
        val repository = InMemoryAssetCategoryRepository()
        val viewModel = viewModel(repository)

        viewModel.onNameChange("  Tiền   điện tử ")
        viewModel.onMethodChange(ValuationMethod.QUANTITY_PRICE)
        viewModel.save()

        assertEquals("id-new", viewModel.state.savedCategoryId)
        val saved = repository.categories.last()
        assertEquals("Tiền điện tử", saved.name)
        assertEquals(ValuationMethod.QUANTITY_PRICE, saved.defaultMethod)
        assertEquals(AssetCategoryStatus.ACTIVE, saved.status)
        assertFalse(saved.isDefault)
    }

    @Test
    fun aNewGroupCountsAsInvestmentAndTurningItOffIsSavedAndIsAChange() {
        val repository = InMemoryAssetCategoryRepository()
        val viewModel = viewModel(repository)
        assertTrue(viewModel.state.countsAsInvestment)

        viewModel.onCountsAsInvestmentChange(false)
        assertTrue(viewModel.state.hasChanges)
        viewModel.onNameChange("Ví điện tử")
        viewModel.save()

        assertFalse(repository.categories.last().countsAsInvestment)
    }

    @Test
    fun editingShowsAndSavesTheStoredSwitch() {
        val repository = InMemoryAssetCategoryRepository(listOf(crypto.copy(countsAsInvestment = false)))
        val viewModel = viewModel(repository, editingId = "c1")
        assertFalse(viewModel.state.countsAsInvestment)
        assertFalse(viewModel.state.hasChanges)

        viewModel.onCountsAsInvestmentChange(true)
        viewModel.save()

        assertTrue(repository.categories.last().countsAsInvestment)
    }

    @Test
    fun anEmptyNameIsCheckedOnSaveAndThenFollowsTheTyping() {
        val viewModel = viewModel()

        viewModel.onNameChange(" ")
        assertNull(viewModel.state.nameError)

        viewModel.save()
        assertEquals(CategoryError.NameEmpty, viewModel.state.nameError)

        viewModel.onNameChange("B")
        assertNull(viewModel.state.nameError)

        viewModel.onNameChange("")
        assertEquals(CategoryError.NameEmpty, viewModel.state.nameError)
        assertNull(viewModel.state.savedCategoryId)
    }

    @Test
    fun aNameOver30CharactersIsTooLongAndShorteningItClearsTheError() {
        val viewModel = viewModel()

        viewModel.onNameChange("a".repeat(31))
        viewModel.save()
        assertEquals(CategoryError.NameTooLong, viewModel.state.nameError)
        assertEquals(31, viewModel.state.nameCount)

        viewModel.onNameChange("a".repeat(30))
        assertNull(viewModel.state.nameError)
    }

    @Test
    fun theNameOfADefaultGroupIsTakenUntilTheNameChanges() {
        val viewModel = viewModel()

        viewModel.onNameChange("tiền gửi")
        viewModel.save()
        assertEquals(CategoryError.NameTaken, viewModel.state.nameError)
        assertNull(viewModel.state.savedCategoryId)

        viewModel.onNameChange("tiền gửi online")
        assertNull(viewModel.state.nameError)
    }

    @Test
    fun theNameOfAnArchivedGroupPointsAtThatGroup() {
        val archived = customCategory("c1", "Bảo hiểm", status = AssetCategoryStatus.ARCHIVED)
        val viewModel = viewModel(InMemoryAssetCategoryRepository(listOf(defaultCategory("cash"), archived)))

        viewModel.onNameChange("BẢO HIỂM")
        viewModel.save()

        assertEquals(CategoryError.NameArchived("c1", "Bảo hiểm"), viewModel.state.nameError)
    }

    @Test
    fun leavingWithoutChangesExitsAndWithChangesAsksFirst() {
        val untouched = viewModel()
        untouched.requestExit()
        assertTrue(untouched.state.exitRequested)

        val typed = viewModel()
        typed.onMethodChange(ValuationMethod.QUANTITY_PRICE)
        typed.requestExit()
        assertTrue(typed.state.showDiscardDialog)
        assertFalse(typed.state.exitRequested)

        typed.dismissDiscard()
        assertFalse(typed.state.showDiscardDialog)
        typed.requestExit()
        typed.confirmDiscard()
        assertTrue(typed.state.exitRequested)
    }

    @Test
    fun editingPrefillsTheStoredGroupWithNoChanges() {
        val state = viewModel(InMemoryAssetCategoryRepository(listOf(crypto)), editingId = "c1").state

        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals("Tiền điện tử", state.name)
        assertEquals(ValuationMethod.QUANTITY_PRICE, state.method)
        assertFalse(state.hasChanges)
    }

    @Test
    fun editingSavesThroughUpdateAndKeepsTheId() {
        val repository = InMemoryAssetCategoryRepository(DefaultAssetCategories.all + crypto)
        val viewModel = viewModel(repository, editingId = "c1")

        viewModel.onNameChange("Crypto")
        viewModel.onMethodChange(ValuationMethod.TOTAL_VALUE)
        viewModel.save()

        assertEquals("c1", viewModel.state.savedCategoryId)
        assertEquals(
            crypto.copy(name = "Crypto", defaultMethod = ValuationMethod.TOTAL_VALUE, updatedAt = 100L),
            repository.categories.last(),
        )
    }

    @Test
    fun editingToAnotherGroupsNameIsTaken() {
        val viewModel = viewModel(InMemoryAssetCategoryRepository(DefaultAssetCategories.all + crypto), "c1")

        viewModel.onNameChange("Vàng")
        viewModel.save()

        assertEquals(CategoryError.NameTaken, viewModel.state.nameError)
    }

    @Test
    fun aMissingGroupCannotBeOpenedForEditing() {
        assertTrue(viewModel(editingId = "missing").state.exitRequested)
    }

    @Test
    fun aDefaultGroupOpensWithItsSwitchAndNeitherArchiveNorDelete() {
        val state = viewModel(editingId = "real_estate").state

        assertTrue(state.isEditing)
        assertTrue(state.isDefault)
        assertEquals("real_estate", state.categoryId)
        assertFalse(state.exitRequested)
        assertFalse(state.countsAsInvestment)
        assertFalse(state.canDelete)
        assertFalse(state.hasChanges)
    }

    @Test
    fun savingADefaultGroupStoresOnlyItsSwitch() {
        val repository = InMemoryAssetCategoryRepository()
        val viewModel = viewModel(repository, editingId = "real_estate")

        viewModel.onCountsAsInvestmentChange(true)
        assertTrue(viewModel.state.hasChanges)
        viewModel.save()

        assertEquals("real_estate", viewModel.state.savedCategoryId)
        assertEquals(
            defaultCategory("real_estate").copy(countsAsInvestment = true, updatedAt = 100L),
            repository.categories.first { it.id == "real_estate" },
        )
    }

    @Test
    fun editingKnowsTheStatusAndWhetherTheGroupMayBeDeleted() {
        assertTrue(viewModel(withAssets(), "c1").state.canDelete)
        assertFalse(viewModel(withAssets(AssetStatus.STOPPED), "c1").state.canDelete)
        assertEquals(AssetCategoryStatus.ACTIVE, viewModel(withAssets(), "c1").state.status)
    }

    @Test
    fun archivingAGroupWithTrackedAssetsShowsTheBlockInsteadOfAsking() {
        val viewModel = viewModel(withAssets(AssetStatus.TRACKED, AssetStatus.STOPPED), "c1")

        viewModel.requestArchive()

        assertEquals(CategoryFormDialog.ArchiveBlocked(1), viewModel.state.dialog)
        viewModel.dismissDialog()
        assertNull(viewModel.state.dialog)
    }

    @Test
    fun archivingAfterTheQuestionStoresItAndLeaves() {
        val repository = withAssets(AssetStatus.STOPPED)
        val viewModel = viewModel(repository, "c1")

        viewModel.requestArchive()
        assertEquals(CategoryFormDialog.ConfirmArchive, viewModel.state.dialog)
        viewModel.confirmArchive()

        assertEquals(AssetCategoryStatus.ARCHIVED, repository.categories.last().status)
        assertNull(viewModel.state.dialog)
        assertTrue(viewModel.state.exitRequested)
    }

    @Test
    fun restoringFromTheMenuStaysOnTheForm() {
        val repository = InMemoryAssetCategoryRepository(listOf(crypto.copy(status = AssetCategoryStatus.ARCHIVED)))
        val viewModel = viewModel(repository, "c1")
        assertEquals(AssetCategoryStatus.ARCHIVED, viewModel.state.status)

        viewModel.restore()

        assertEquals(AssetCategoryStatus.ACTIVE, viewModel.state.status)
        assertEquals(AssetCategoryStatus.ACTIVE, repository.categories.single().status)
        assertFalse(viewModel.state.exitRequested)
    }

    @Test
    fun deletingAfterTheQuestionRemovesTheGroupAndLeaves() {
        val repository = withAssets()
        val viewModel = viewModel(repository, "c1")

        viewModel.requestDelete()
        assertEquals(CategoryFormDialog.ConfirmDelete, viewModel.state.dialog)
        viewModel.confirmDelete()

        assertTrue(repository.categories.none { it.id == "c1" })
        assertTrue(viewModel.state.exitRequested)
    }

    @Test
    fun restoringTheArchivedNamesakeGoesOnAsIfItWereSaved() {
        val archived = customCategory("c3", "Xe", status = AssetCategoryStatus.ARCHIVED)
        val repository = InMemoryAssetCategoryRepository(DefaultAssetCategories.all + archived)
        val viewModel = viewModel(repository)

        viewModel.onNameChange("xe")
        viewModel.save()
        viewModel.restoreArchived()

        assertEquals("c3", viewModel.state.savedCategoryId)
        assertEquals(AssetCategoryStatus.ACTIVE, repository.categories.last().status)
    }

    // ---- S-207: changing "Tính vào phần đầu tư" asks first when the group has assets ----

    private fun flat(
        id: String,
        status: AssetStatus = AssetStatus.TRACKED,
    ) = storedAsset(id, id, status = status).copy(categoryId = "real_estate")

    /** The default groups with [flats] in real estate, and the repositories that hold their values. */
    private class Flats(
        val categories: InMemoryAssetCategoryRepository,
        val assets: InMemoryAssetRepository,
    )

    private fun flats(vararg statuses: AssetStatus): Flats {
        val list = statuses.mapIndexed { i, status -> flat("flat$i", status) }
        return Flats(
            InMemoryAssetCategoryRepository(DefaultAssetCategories.all, list),
            InMemoryAssetRepository(list, list.map { sampleValuation(it.id, "2500000000") }),
        )
    }

    private fun CategoryFormViewModel.turnRealEstateOn() {
        onCountsAsInvestmentChange(true)
        save()
    }

    @Test
    fun changingTheSwitchOfAGroupWithAssetsAsksBeforeSavingAndNothingIsStored() {
        val flats = flats(AssetStatus.TRACKED)
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)

        viewModel.turnRealEstateOn()

        assertEquals(
            CategoryFormDialog.ConfirmRecalculate(1, BigDecimal("2500000000"), turningOn = true),
            viewModel.state.dialog,
        )
        assertNull(viewModel.state.savedCategoryId)
        assertFalse(
            flats.categories.categories
                .first { it.id == "real_estate" }
                .countsAsInvestment,
        )
    }

    @Test
    fun theQuestionCountsOnlyTrackedAssetsAndSumsTheirValues() {
        val flats = flats(AssetStatus.TRACKED, AssetStatus.TRACKED, AssetStatus.STOPPED)
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)

        viewModel.turnRealEstateOn()

        assertEquals(
            CategoryFormDialog.ConfirmRecalculate(2, BigDecimal("5000000000"), turningOn = true),
            viewModel.state.dialog,
        )
    }

    @Test
    fun aGroupWithOnlyStoppedAssetsStillAsksButHasNothingTracked() {
        val flats = flats(AssetStatus.STOPPED)
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)

        viewModel.turnRealEstateOn()

        assertEquals(
            CategoryFormDialog.ConfirmRecalculate(0, BigDecimal.ZERO, turningOn = true),
            viewModel.state.dialog,
        )
    }

    @Test
    fun turningTheSwitchOffAsksWithTheOtherDirection() {
        val flats = flats(AssetStatus.TRACKED)
        val categories = flats.categories.also { runBlockingUpdate(it, "real_estate", true) }
        val viewModel = viewModel(categories, "real_estate", flats.assets)

        viewModel.onCountsAsInvestmentChange(false)
        viewModel.save()

        assertEquals(false, (viewModel.state.dialog as CategoryFormDialog.ConfirmRecalculate).turningOn)
    }

    private fun runBlockingUpdate(
        repository: InMemoryAssetCategoryRepository,
        id: String,
        invests: Boolean,
    ) = kotlinx.coroutines.runBlocking {
        repository.update(repository.get(id)!!.copy(countsAsInvestment = invests))
    }

    @Test
    fun aGroupWithoutAssetsSavesTheNewSwitchAtOnce() {
        val flats = flats()
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)

        viewModel.turnRealEstateOn()

        assertNull(viewModel.state.dialog)
        assertEquals("real_estate", viewModel.state.savedCategoryId)
        assertTrue(
            flats.categories.categories
                .first { it.id == "real_estate" }
                .countsAsInvestment,
        )
    }

    @Test
    fun savingWithTheSwitchUnchangedNeverAsks() {
        val flats = flats(AssetStatus.TRACKED)
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)

        viewModel.save()

        assertNull(viewModel.state.dialog)
        assertEquals("real_estate", viewModel.state.savedCategoryId)
    }

    @Test
    fun cancellingTheQuestionStoresNothingAndKeepsTheSwitchAsGestured() {
        val flats = flats(AssetStatus.TRACKED)
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)
        viewModel.turnRealEstateOn()

        viewModel.dismissDialog()

        assertNull(viewModel.state.dialog)
        assertNull(viewModel.state.savedCategoryId)
        assertTrue(viewModel.state.countsAsInvestment)
        assertFalse(
            flats.categories.categories
                .first { it.id == "real_estate" }
                .countsAsInvestment,
        )
    }

    @Test
    fun confirmingTheQuestionSavesTheSwitch() {
        val flats = flats(AssetStatus.TRACKED)
        val viewModel = viewModel(flats.categories, "real_estate", flats.assets)
        viewModel.turnRealEstateOn()

        viewModel.confirmRecalculate()

        assertNull(viewModel.state.dialog)
        assertEquals("real_estate", viewModel.state.savedCategoryId)
        assertTrue(
            flats.categories.categories
                .first { it.id == "real_estate" }
                .countsAsInvestment,
        )
    }

    @Test
    fun anOwnGroupWithAssetsAsksToo() {
        val tracked = storedAsset("btc", "Bitcoin").copy(categoryId = "c1")
        val categories = InMemoryAssetCategoryRepository(DefaultAssetCategories.all + crypto, listOf(tracked))
        val assets = InMemoryAssetRepository(listOf(tracked), listOf(sampleValuation("btc", "30000000")))
        val viewModel = viewModel(categories, "c1", assets)

        viewModel.onCountsAsInvestmentChange(false)
        viewModel.save()

        assertEquals(
            CategoryFormDialog.ConfirmRecalculate(1, BigDecimal("30000000"), turningOn = false),
            viewModel.state.dialog,
        )
    }

    @Test
    fun aNewGroupNeverAsks() {
        val viewModel = viewModel()

        viewModel.onNameChange("Bảo hiểm")
        viewModel.onCountsAsInvestmentChange(false)
        viewModel.save()

        assertNull(viewModel.state.dialog)
        assertEquals("id-new", viewModel.state.savedCategoryId)
    }
}
