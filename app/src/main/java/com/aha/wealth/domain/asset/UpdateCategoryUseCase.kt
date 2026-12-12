package com.aha.wealth.domain.asset

import com.aha.wealth.core.common.Clock
import com.aha.wealth.core.common.NameNormalizer
import javax.inject.Inject

/**
 * G4: a custom group's name, default method and F-013 investment switch; the assets already in it keep their method.
 * A default group takes only the switch (F-101), whatever name or method comes with it.
 */
class UpdateCategoryUseCase @Inject constructor(
    private val repository: AssetCategoryRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(
        categoryId: String,
        input: CategoryInput,
    ): CategoryResult {
        val category = repository.get(categoryId) ?: return CategoryResult.Invalid(CategoryError.NotFound)
        if (category.isDefault) {
            repository.update(
                category.copy(countsAsInvestment = input.countsAsInvestment, updatedAt = clock.nowMillis()),
            )
            return CategoryResult.Saved(categoryId)
        }
        val name = NameNormalizer.displayName(input.name)
        CategoryValidation.nameError(name)?.let { return CategoryResult.Invalid(it) }
        repository
            .findByNameKey(NameNormalizer.key(name))
            ?.takeIf { it.id != categoryId }
            ?.let { return CategoryResult.Invalid(it.asNameConflict()) }

        repository.update(
            category.copy(
                name = name,
                defaultMethod = input.defaultMethod,
                countsAsInvestment = input.countsAsInvestment,
                updatedAt = clock.nowMillis(),
            ),
        )
        return CategoryResult.Saved(categoryId)
    }
}
