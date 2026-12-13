package com.aha.wealth.presentation.asset.category.form

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aha.wealth.R
import com.aha.wealth.domain.asset.CategoryError
import com.aha.wealth.domain.asset.CategoryValidation

@Composable
fun CategoryError.message(): String =
    when (this) {
        CategoryError.NameEmpty -> {
            stringResource(R.string.category_error_name_empty)
        }

        CategoryError.NameTooLong -> {
            stringResource(R.string.category_error_name_too_long, CategoryValidation.NAME_MAX_LENGTH)
        }

        CategoryError.NameTaken -> {
            stringResource(R.string.category_error_name_taken)
        }

        is CategoryError.NameArchived -> {
            stringResource(R.string.category_error_name_archived, name)
        }

        CategoryError.NotFound -> {
            stringResource(R.string.category_error_not_found)
        }
    }
