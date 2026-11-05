package top.lilink.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import top.lilink.app.ui.theme.LiLinkColors
import top.lilink.app.ui.theme.LiLinkRadius
import top.lilink.app.ui.theme.LiLinkSpacing

/**
 * Label-above-field layout used by every form screen, mirroring `.ui-field` on the web.
 * The error text replaces the hint line instead of resizing the form.
 */
@Composable
fun LiLinkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    hint: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = LiLinkColors.InkSecondary,
            modifier = Modifier.padding(bottom = LiLinkSpacing.Sm),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            isError = error != null,
            placeholder = placeholder?.let {
                { Text(text = it, style = MaterialTheme.typography.bodyLarge, color = LiLinkColors.InkMuted) }
            },
            textStyle = MaterialTheme.typography.bodyLarge,
            visualTransformation = visualTransformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
                // Emails, codes and passwords are never sentence-cased; an auto-capitalised first
                // letter silently turns a valid login into a failed one on IMEs that guess wrongly.
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(LiLinkRadius.Field),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = LiLinkColors.Surface,
                unfocusedContainerColor = LiLinkColors.Surface,
                disabledContainerColor = LiLinkColors.SurfaceMuted,
                focusedIndicatorColor = LiLinkColors.Brand,
                unfocusedIndicatorColor = LiLinkColors.Border,
                errorIndicatorColor = LiLinkColors.Danger,
                cursorColor = LiLinkColors.Brand,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        val supportingText = error ?: hint
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = if (error != null) LiLinkColors.Danger else LiLinkColors.InkMuted,
                modifier = Modifier.padding(top = LiLinkSpacing.Sm),
            )
        }
    }
}

@Composable
fun LiLinkPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
) {
    var visible by remember { mutableStateOf(false) }
    LiLinkTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        error = error,
        hint = hint,
        enabled = enabled,
        imeAction = imeAction,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(
                    text = if (visible) "隐藏" else "显示",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LiLinkColors.InkSecondary,
                )
            }
        },
    )
}

/** The API's one-time codes are always exactly six digits. */
@Composable
fun LiLinkCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String = "验证码",
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
) {
    LiLinkTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }.take(6)) },
        label = label,
        modifier = modifier,
        placeholder = "6 位数字",
        error = error,
        hint = hint,
        enabled = enabled,
        keyboardType = KeyboardType.NumberPassword,
        imeAction = ImeAction.Done,
    )
}
