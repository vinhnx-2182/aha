package com.aha.wealth.data.asset

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import app.cash.turbine.test
import com.aha.wealth.core.database.AhaDatabase
import com.aha.wealth.core.database.withAhaSetup
import com.aha.wealth.data.platform.PlatformEntity
import com.aha.wealth.domain.asset.AssetCategory
import com.aha.wealth.domain.asset.AssetCategoryStatus
import com.aha.wealth.domain.asset.AssetUnit
import com.aha.wealth.domain.asset.DefaultAssetCategories
import com.aha.wealth.domain.asset.ValuationMethod
import com.aha.wealth.domain.platform.PlatformStatus
import com.aha.wealth.domain.platform.PlatformType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomAssetCategoryRepositoryTest {
    private val database =
        Room
            .inMemoryDatabaseBuilder<AhaDatabase>()
            .setDriver(BundledSQLiteDriver())
            .withAhaSetup()
            .build()
    private val dao = database.categoryDao()
    private val repository = RoomAssetCategoryRepository(dao)

    @After
    fun closeDatabase() = database.close()

    private fun customRow(
        id: String,
        method: String,
        sortOrder: Int,
    ) = AssetCategoryEntity(id, false, "Nhóm $id", method, sortOrder, "nhóm $id", "ARCHIVED", 7L, 5L, 6L, 90, true)

    @Test
    fun theNineDefaultGroupsKeepTheirUnitsAndMethods() =
        runTest {
            val groups = repository.observeAll().first()

            assertEquals(
                DefaultAssetCategories.all.map { Triple(it.id, it.defaultMethod, it.units) },
                groups.map { Triple(it.id, it.defaultMethod, it.units) },
            )
            assertEquals((1..9).toList(), groups.map { it.sortOrder })
            assertEquals(List(9) { true to null }, groups.map { it.isDefault to it.name })
            assertEquals(listOf(35, 35, 35, 35, 35, 35, 365, 365, 35), groups.map { it.staleAfterDays })
            assertEquals(
                listOf(false, true, true, true, true, true, true, false, true),
                groups.map { it.countsAsInvestment },
            )
        }

    @Test
    fun aCustomGroupOffersBothMethodsWithTheUnitDonVi() =
        runTest {
            dao.insert(customRow("c1", "QUANTITY_PRICE", 100))
            dao.insert(customRow("c2", "TOTAL_VALUE", 101))

            val custom = repository.observeAll().first().drop(9)

            assertEquals(
                listOf(
                    AssetCategory(
                        "c1",
                        ValuationMethod.QUANTITY_PRICE,
                        listOf(AssetUnit.UNIT),
                        isDefault = false,
                        name = "Nhóm c1",
                        status = AssetCategoryStatus.ARCHIVED,
                        sortOrder = 100,
                        archivedAt = 7L,
                        createdAt = 5L,
                        updatedAt = 6L,
                        staleAfterDays = 90,
                    ),
                    AssetCategory(
                        "c2",
                        ValuationMethod.TOTAL_VALUE,
                        listOf(AssetUnit.UNIT),
                        isDefault = false,
                        name = "Nhóm c2",
                        status = AssetCategoryStatus.ARCHIVED,
                        sortOrder = 101,
                        archivedAt = 7L,
                        createdAt = 5L,
                        updatedAt = 6L,
                        staleAfterDays = 90,
                    ),
                ),
                custom,
            )
            assertEquals(ValuationMethod.QUANTITY_PRICE, repository.get("c1")?.defaultMethod)
            assertEquals(listOf(AssetUnit.CHI, AssetUnit.LUONG, AssetUnit.GRAM), repository.get("gold")?.units)
            assertNull(repository.get("missing"))
        }

    @Test
    fun anInsertedGroupIsFoundByTheKeyOfItsNameAndRaisesTheLastSortOrder() =
        runTest {
            assertEquals(9, repository.maxSortOrder())
            val crypto =
                AssetCategory(
                    "c1",
                    ValuationMethod.TOTAL_VALUE,
                    listOf(AssetUnit.UNIT),
                    isDefault = false,
                    name = "Tiền điện tử",
                    sortOrder = 100,
                    createdAt = 5L,
                    updatedAt = 5L,
                )

            repository.insert(crypto)

            assertEquals(crypto, repository.findByNameKey("tiền điện tử"))
            assertEquals("deposit", repository.findByNameKey("tiền gửi")?.id)
            assertEquals(100, repository.maxSortOrder())
        }

    @Test
    fun anUpdatedGroupIsStoredWithTheKeyOfItsNewName() =
        runTest {
            val crypto =
                AssetCategory(
                    "c1",
                    ValuationMethod.TOTAL_VALUE,
                    listOf(AssetUnit.UNIT),
                    isDefault = false,
                    name = "Tiền điện tử",
                    sortOrder = 100,
                    createdAt = 5L,
                    updatedAt = 5L,
                )
            repository.insert(crypto)
            val renamed = crypto.copy(name = "Crypto", defaultMethod = ValuationMethod.QUANTITY_PRICE, updatedAt = 8L)

            repository.update(renamed)

            assertEquals(renamed, repository.get("c1"))
            assertEquals("c1", repository.findByNameKey("crypto")?.id)
            assertNull(repository.findByNameKey("tiền điện tử"))
        }

    @Test
    fun aGroupKeepsTheStaleThresholdItIsGiven() =
        runTest {
            val group =
                AssetCategory(
                    "c9",
                    ValuationMethod.TOTAL_VALUE,
                    AssetCategory.CUSTOM_UNITS,
                    isDefault = false,
                    name = "Xe",
                    sortOrder = 10,
                )
            repository.insert(group)
            assertEquals(35, repository.get("c9")?.staleAfterDays)

            repository.update(group.copy(staleAfterDays = 180))

            assertEquals(180, repository.get("c9")?.staleAfterDays)
        }

    @Test
    fun countsAndDeletionFollowTheAssetsOfTheGroup() =
        runTest {
            dao.insert(customRow("c1", "TOTAL_VALUE", 100).copy(status = "ACTIVE", archivedAt = null))
            dao.insert(customRow("c2", "TOTAL_VALUE", 101).copy(status = "ACTIVE", archivedAt = null))
            database.platformDao().insert(
                PlatformEntity("vcb", "VCB", "vcb", PlatformType.BANK, null, PlatformStatus.ACTIVE, null, 1L, 1L),
            )
            database.assetDao().insertAsset(
                AssetEntity(
                    "a",
                    "A",
                    "a",
                    "c1",
                    "vcb",
                    "TOTAL_VALUE",
                    null,
                    "VND",
                    null,
                    null,
                    "TRACKED",
                    null,
                    1L,
                    1L,
                ),
            )
            database.assetDao().insertAsset(
                AssetEntity("b", "B", "b", "c1", "vcb", "TOTAL_VALUE", null, "VND", null, null, "STOPPED", 2L, 1L, 1L),
            )

            assertEquals(1, repository.trackedAssetCount("c1"))
            assertEquals(2, repository.assetCount("c1"))
            assertEquals(0, repository.assetCount("c2"))

            repository.delete("c2")

            assertNull(repository.get("c2"))
        }

    @Test
    fun updateAllWritesEveryGroupInOneChange() =
        runTest {
            dao.insert(customRow("c1", "TOTAL_VALUE", 100))
            val before = repository.observeAll().first()
            val bond = before.first { it.id == "bond" }
            val custom = before.first { it.id == "c1" }

            repository.observeAll().test {
                awaitItem()
                repository.updateAll(listOf(bond.copy(staleAfterDays = 60), custom.copy(staleAfterDays = 14)))

                val after = awaitItem()
                assertEquals(
                    60 to 14,
                    after.first { it.id == "bond" }.staleAfterDays to after.first { it.id == "c1" }.staleAfterDays,
                )
            }
        }
}
