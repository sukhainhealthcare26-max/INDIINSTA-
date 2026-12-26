package com.example.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.filters.FilterCategory
import com.example.filters.PhotoFilter
import com.example.ui.theme.IgBlue

@StringRes
fun FilterCategory.labelRes(): Int = when (this) {
    FilterCategory.ALL -> R.string.filter_category_all
    FilterCategory.CLASSIC -> R.string.filter_category_classic
    FilterCategory.WARM -> R.string.filter_category_warm
    FilterCategory.COOL -> R.string.filter_category_cool
    FilterCategory.CINEMA -> R.string.filter_category_cinema
    FilterCategory.MONO -> R.string.filter_category_mono
}

/**
 * Shared horizontal category selector (`All`, `Classic`, `Warm`, `Cool`, `Cinema`, `B&W`)
 * for browsing the full [PhotoFilter] catalog with 48.dp touch targets.
 */
@Composable
fun FilterCategoryChipBar(
    selectedCategory: FilterCategory,
    onSelectCategory: (FilterCategory) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
    tagPrefix: String = "filter_category_chip_",
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp)
) {
    LazyRow(
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${tagPrefix}row")
    ) {
        items(FilterCategory.entries, key = { it.id }) { category ->
            val selected = selectedCategory == category
            val count = PhotoFilter.forCategory(category).size
            val labelText = if (category == FilterCategory.ALL) {
                "${stringResource(category.labelRes())} ($count)"
            } else {
                stringResource(category.labelRes())
            }

            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(category) },
                label = {
                    Text(
                        text = labelText,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = if (darkSurface) {
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IgBlue,
                        selectedLabelColor = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.55f),
                        labelColor = Color.White.copy(alpha = 0.88f)
                    )
                } else {
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = IgBlue,
                        selectedLabelColor = Color.White,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("$tagPrefix${category.id}")
            )
        }
    }
}
