// The round profile picture of the account: the first letter of the email, or a person while signed out.
package com.emberr.presentation.account.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.user2
import org.jetbrains.compose.resources.painterResource

private const val LETTER_SHARE_OF_AVATAR = 0.46f
private const val PERSON_ICON_SHARE_OF_AVATAR = 0.5f

/** Shows the letter of the signed-in account, or a person icon when the email is null. */
@Composable
internal fun AccountAvatar(email: String?, size: Dp, modifier: Modifier = Modifier) {
    val letter = email?.let { signedInEmail -> accountLetter(signedInEmail) }
    val backgroundColor = if (letter != null) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    }

    Box(
        modifier = modifier.size(size).clip(CircleShape).background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        if (letter != null) {
            val letterSize = with(LocalDensity.current) { (size * LETTER_SHARE_OF_AVATAR).toSp() }
            Text(
                text = letter,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = letterSize,
                    lineHeight = letterSize,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Icon(
                painter = painterResource(Res.drawable.user2),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.size(size * PERSON_ICON_SHARE_OF_AVATAR)
            )
        }
    }
}

/** The first letter or digit of the email, in upper case. */
private fun accountLetter(email: String): String? =
    email.firstOrNull { character -> character.isLetterOrDigit() }?.uppercase()
