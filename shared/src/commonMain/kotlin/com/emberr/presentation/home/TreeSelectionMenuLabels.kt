// Labels for the notes and folders selection menus: favorite and delete wording that follows what is selected.
package com.emberr.presentation.home

import androidx.compose.runtime.Composable
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.home_add_to_favorites
import emberr.shared.generated.resources.home_delete_items
import emberr.shared.generated.resources.home_menu_favorite
import emberr.shared.generated.resources.home_menu_unfavorite
import emberr.shared.generated.resources.home_remove_from_favorites
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Returns "Add to Favorites" or "Remove from Favorites" for the selected notes. */
@Composable
fun TreeSelectionMenu.favoriteLabel(): String =
    if (makeFavorite) stringResource(Res.string.home_add_to_favorites)
    else stringResource(Res.string.home_remove_from_favorites)

/** Returns the short "Favorite" or "Unfavorite" that fits the desktop sidebar's right-click menu. */
@Composable
fun TreeSelectionMenu.shortFavoriteLabel(): String =
    if (makeFavorite) stringResource(Res.string.home_menu_favorite)
    else stringResource(Res.string.home_menu_unfavorite)

/** Returns "Delete", or "Delete n items" when several are selected. */
@Composable
fun TreeSelectionMenu.deleteLabel(): String =
    if (selectedCount > 1) pluralStringResource(Res.plurals.home_delete_items, selectedCount, selectedCount)
    else stringResource(Res.string.common_delete)
