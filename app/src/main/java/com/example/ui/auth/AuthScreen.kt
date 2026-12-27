package com.example.ui.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.AuthError
import com.example.auth.AuthMode
import com.example.auth.AuthUiState
import com.example.auth.PasswordPolicyCheck
import com.example.auth.PasswordStrength
import com.example.auth.UserRole
import com.example.firebase.onGoogleSignInClicked
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldChampagne
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun AuthScreen(
  uiState: AuthUiState,
  onSwitchMode: (AuthMode) -> Unit,
  onFullNameChange: (String) -> Unit,
  onIdentifierChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onConfirmPasswordChange: (String) -> Unit,
  onRoleChange: (UserRole) -> Unit,
  onRememberMeChange: (Boolean) -> Unit,
  onSubmitLogin: () -> Unit,
  onSubmitSignUp: () -> Unit,
  onGoogleAuthSuccess: () -> Unit = {},
) {
  val bgColor = MaterialTheme.colorScheme.background
  val goldGlowColor = GoldBright.copy(alpha = 0.16f)
  val gridLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(bgColor)
        .drawBehind {
          // Subtle architectural blueprint grid
          val step = 36.dp.toPx()
          var x = 0f
          while (x <= size.width) {
            drawLine(
              color = gridLineColor,
              start = Offset(x, 0f),
              end = Offset(x, size.height),
              strokeWidth = 1f,
            )
            x += step
          }
          var y = 0f
          while (y <= size.height) {
            drawLine(
              color = gridLineColor,
              start = Offset(0f, y),
              end = Offset(size.width, y),
              strokeWidth = 1f,
            )
            y += step
          }
          // Atmospheric champagne-gold radial glow at top center
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(goldGlowColor, Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.12f),
                radius = size.maxDimension * 0.55f,
              ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.5f, size.height * 0.12f),
          )
        }
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .imePadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(modifier = Modifier.height(8.dp))

      // Brand Emblem Header
      Surface(
        modifier = Modifier.size(84.dp),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF15161A),
        border = BorderStroke(1.5.dp, Brush.linearGradient(listOf(GoldChampagne, GoldPrimary))),
        shadowElevation = 10.dp,
      ) {
        Image(
          painter = painterResource(id = R.drawable.tc_launcher_icon_1798303198054),
          contentDescription = stringResource(R.string.brand_logo_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      Text(
        text = stringResource(R.string.app_name).uppercase(),
        style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 2.6.sp),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.brand_tagline),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      Spacer(modifier = Modifier.height(22.dp))

      // Main Auth Card
      Surface(
        modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
          // Segmented Login / Sign Up Switcher
          AuthModeToggle(
            mode = uiState.mode,
            onSwitchMode = onSwitchMode,
          )

          Spacer(modifier = Modifier.height(18.dp))

          // Notices (expired / signed out)
          AnimatedVisibility(visible = uiState.noticeExpired || uiState.noticeSignedOut) {
            StatusBanner(
              text =
                if (uiState.noticeExpired) {
                  stringResource(R.string.msg_session_expired)
                } else {
                  stringResource(R.string.msg_signed_out)
                },
              isError = uiState.noticeExpired,
              icon = if (uiState.noticeExpired) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
              modifier = Modifier.padding(bottom = 14.dp),
            )
          }

          AnimatedVisibility(visible = uiState.error != null) {
            uiState.error?.let { error ->
              StatusBanner(
                text = authErrorMessage(error),
                isError = true,
                icon = Icons.Outlined.ErrorOutline,
                modifier =
                  Modifier.padding(bottom = 14.dp).testTag("auth_error_banner"),
              )
            }
          }

          AnimatedContent(
            targetState = uiState.mode,
            transitionSpec = {
              val dir = if (targetState == AuthMode.SIGNUP) 1 else -1
              (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { dir * it / 5 } +
                fadeIn()) togetherWith
                (slideOutHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -dir * it / 5 } +
                  fadeOut())
            },
            label = "auth_mode_transition",
          ) { mode ->
            when (mode) {
              AuthMode.LOGIN ->
                LoginForm(
                  uiState = uiState,
                  onIdentifierChange = onIdentifierChange,
                  onPasswordChange = onPasswordChange,
                  onRememberMeChange = onRememberMeChange,
                  onSubmitLogin = onSubmitLogin,
                  onGoSignUp = { onSwitchMode(AuthMode.SIGNUP) },
                )
              AuthMode.SIGNUP ->
                SignUpForm(
                  uiState = uiState,
                  onFullNameChange = onFullNameChange,
                  onIdentifierChange = onIdentifierChange,
                  onPasswordChange = onPasswordChange,
                  onConfirmPasswordChange = onConfirmPasswordChange,
                  onRoleChange = onRoleChange,
                  onRememberMeChange = onRememberMeChange,
                  onSubmitSignUp = onSubmitSignUp,
                  onGoLogin = { onSwitchMode(AuthMode.LOGIN) },
                )
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          GoogleSignInDividerAndButton(
            onAuthSuccess = onGoogleAuthSuccess,
          )
        }
      }

      Spacer(modifier = Modifier.height(18.dp))

      // Security Assurance Footer
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Outlined.Shield,
          contentDescription = null,
          tint = GoldPrimary,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.security_footer_note),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Start,
        )
      }

      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@Composable
private fun AuthModeToggle(
  mode: AuthMode,
  onSwitchMode: (AuthMode) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Row(modifier = Modifier.fillMaxWidth().padding(4.dp)) {
      ModeTabItem(
        label = stringResource(R.string.auth_tab_login),
        selected = mode == AuthMode.LOGIN,
        onClick = { onSwitchMode(AuthMode.LOGIN) },
        modifier = Modifier.weight(1f).testTag("tab_login"),
      )
      ModeTabItem(
        label = stringResource(R.string.auth_tab_signup),
        selected = mode == AuthMode.SIGNUP,
        onClick = { onSwitchMode(AuthMode.SIGNUP) },
        modifier = Modifier.weight(1f).testTag("tab_signup"),
      )
    }
  }
}

@Composable
private fun ModeTabItem(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
      label = "tab_bg",
    )
  val textColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
      label = "tab_fg",
    )
  Surface(
    onClick = onClick,
    modifier = modifier.height(48.dp),
    shape = RoundedCornerShape(11.dp),
    color = bgColor,
    shadowElevation = if (selected) 2.dp else 0.dp,
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = textColor,
      )
    }
  }
}

@Composable
private fun LoginForm(
  uiState: AuthUiState,
  onIdentifierChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onRememberMeChange: (Boolean) -> Unit,
  onSubmitLogin: () -> Unit,
  onGoSignUp: () -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var showPassword by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.auth_login_heading),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = stringResource(R.string.auth_login_subheading),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    if (!uiState.hasAnyAccount) {
      Spacer(modifier = Modifier.height(12.dp))
      StatusBanner(
        text = stringResource(R.string.error_no_accounts_hint),
        isError = false,
        icon = Icons.Outlined.Info,
      )
    }

    Spacer(modifier = Modifier.height(16.dp))

    OutlinedTextField(
      value = uiState.identifier,
      onValueChange = onIdentifierChange,
      label = { Text(stringResource(R.string.label_identifier)) },
      placeholder = { Text(stringResource(R.string.hint_identifier)) },
      leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
      singleLine = true,
      enabled = !uiState.isSubmitting,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
      shape = RoundedCornerShape(14.dp),
      colors = authFieldColors(),
      modifier = Modifier.fillMaxWidth().testTag("login_identifier_input"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    OutlinedTextField(
      value = uiState.password,
      onValueChange = onPasswordChange,
      label = { Text(stringResource(R.string.label_password)) },
      placeholder = { Text(stringResource(R.string.hint_password)) },
      leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
      trailingIcon = {
        IconButton(
          onClick = { showPassword = !showPassword },
          modifier = Modifier.testTag("login_toggle_password"),
        ) {
          Icon(
            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            contentDescription =
              stringResource(
                if (showPassword) R.string.action_hide_password else R.string.action_show_password
              ),
            modifier = Modifier.size(22.dp),
          )
        }
      },
      visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
      singleLine = true,
      enabled = !uiState.isSubmitting,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
      keyboardActions =
        KeyboardActions(
          onDone = {
            focusManager.clearFocus()
            onSubmitLogin()
          }
        ),
      shape = RoundedCornerShape(14.dp),
      colors = authFieldColors(),
      modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
    )

    Spacer(modifier = Modifier.height(10.dp))

    RememberMeRow(
      checked = uiState.rememberMe,
      onCheckedChange = onRememberMeChange,
      enabled = !uiState.isSubmitting,
    )

    Spacer(modifier = Modifier.height(16.dp))

    PrimaryGoldButton(
      text = stringResource(R.string.action_sign_in),
      isLoading = uiState.isSubmitting,
      enabled = !uiState.isSubmitting && uiState.lockoutRemainingSeconds == 0,
      onClick = {
        focusManager.clearFocus()
        onSubmitLogin()
      },
      modifier = Modifier.testTag("login_submit_button"),
    )

    Spacer(modifier = Modifier.height(8.dp))

    TextButton(
      onClick = onGoSignUp,
      modifier = Modifier.align(Alignment.CenterHorizontally).height(48.dp).testTag("go_signup_button"),
    ) {
      Text(
        text = stringResource(R.string.action_switch_to_signup),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun SignUpForm(
  uiState: AuthUiState,
  onFullNameChange: (String) -> Unit,
  onIdentifierChange: (String) -> Unit,
  onPasswordChange: (String) -> Unit,
  onConfirmPasswordChange: (String) -> Unit,
  onRoleChange: (UserRole) -> Unit,
  onRememberMeChange: (Boolean) -> Unit,
  onSubmitSignUp: () -> Unit,
  onGoLogin: () -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var showPassword by remember { mutableStateOf(false) }
  var showConfirm by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.auth_signup_heading),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = stringResource(R.string.auth_signup_subheading),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(16.dp))

    OutlinedTextField(
      value = uiState.fullName,
      onValueChange = onFullNameChange,
      label = { Text(stringResource(R.string.label_full_name)) },
      placeholder = { Text(stringResource(R.string.hint_full_name)) },
      leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
      singleLine = true,
      enabled = !uiState.isSubmitting,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
      shape = RoundedCornerShape(14.dp),
      colors = authFieldColors(),
      modifier = Modifier.fillMaxWidth().testTag("signup_name_input"),
    )

    Spacer(modifier = Modifier.height(12.dp))

    OutlinedTextField(
      value = uiState.identifier,
      onValueChange = onIdentifierChange,
      label = { Text(stringResource(R.string.label_identifier)) },
      placeholder = { Text(stringResource(R.string.hint_identifier)) },
      leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
      singleLine = true,
      enabled = !uiState.isSubmitting,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
      shape = RoundedCornerShape(14.dp),
      colors = authFieldColors(),
      modifier = Modifier.fillMaxWidth().testTag("signup_identifier_input"),
    )

    Spacer(modifier = Modifier.height(14.dp))

    Text(
      text = stringResource(R.string.label_role),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      RoleChoiceCard(
        title = stringResource(R.string.role_admin),
        subtitle = stringResource(R.string.role_admin_desc),
        icon = Icons.Outlined.AdminPanelSettings,
        selected = uiState.selectedRole == UserRole.ADMIN,
        onClick = { onRoleChange(UserRole.ADMIN) },
        modifier = Modifier.weight(1f).testTag("role_admin_card"),
      )
      RoleChoiceCard(
        title = stringResource(R.string.role_employee),
        subtitle = stringResource(R.string.role_employee_desc),
        icon = Icons.Outlined.Person,
        selected = uiState.selectedRole == UserRole.EMPLOYEE,
        onClick = { onRoleChange(UserRole.EMPLOYEE) },
        modifier = Modifier.weight(1f).testTag("role_employee_card"),
      )
    }

    Spacer(modifier = Modifier.height(14.dp))

    OutlinedTextField(
      value = uiState.password,
      onValueChange = onPasswordChange,
      label = { Text(stringResource(R.string.label_password)) },
      placeholder = { Text(stringResource(R.string.hint_password)) },
      leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
      trailingIcon = {
        IconButton(
          onClick = { showPassword = !showPassword },
          modifier = Modifier.testTag("signup_toggle_password"),
        ) {
          Icon(
            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            contentDescription =
              stringResource(
                if (showPassword) R.string.action_hide_password else R.string.action_show_password
              ),
            modifier = Modifier.size(22.dp),
          )
        }
      },
      visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
      singleLine = true,
      enabled = !uiState.isSubmitting,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
      shape = RoundedCornerShape(14.dp),
      colors = authFieldColors(),
      modifier = Modifier.fillMaxWidth().testTag("signup_password_input"),
    )

    AnimatedVisibility(visible = uiState.password.isNotEmpty()) {
      PasswordStrengthIndicator(
        policy = uiState.passwordPolicy,
        modifier = Modifier.padding(top = 10.dp),
      )
    }

    Spacer(modifier = Modifier.height(12.dp))

    val mismatch =
      uiState.confirmPassword.isNotEmpty() && uiState.password != uiState.confirmPassword
    OutlinedTextField(
      value = uiState.confirmPassword,
      onValueChange = onConfirmPasswordChange,
      label = { Text(stringResource(R.string.label_confirm_password)) },
      placeholder = { Text(stringResource(R.string.hint_confirm_password)) },
      leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
      trailingIcon = {
        IconButton(
          onClick = { showConfirm = !showConfirm },
          modifier = Modifier.testTag("signup_toggle_confirm"),
        ) {
          Icon(
            imageVector = if (showConfirm) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            contentDescription =
              stringResource(
                if (showConfirm) R.string.action_hide_password else R.string.action_show_password
              ),
            modifier = Modifier.size(22.dp),
          )
        }
      },
      isError = mismatch,
      supportingText =
        if (mismatch) {
          { Text(stringResource(R.string.error_password_mismatch)) }
        } else null,
      visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
      singleLine = true,
      enabled = !uiState.isSubmitting,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
      keyboardActions =
        KeyboardActions(
          onDone = {
            focusManager.clearFocus()
            onSubmitSignUp()
          }
        ),
      shape = RoundedCornerShape(14.dp),
      colors = authFieldColors(),
      modifier = Modifier.fillMaxWidth().testTag("signup_confirm_input"),
    )

    Spacer(modifier = Modifier.height(8.dp))

    RememberMeRow(
      checked = uiState.rememberMe,
      onCheckedChange = onRememberMeChange,
      enabled = !uiState.isSubmitting,
    )

    Spacer(modifier = Modifier.height(16.dp))

    PrimaryGoldButton(
      text = stringResource(R.string.action_create_account),
      isLoading = uiState.isSubmitting,
      enabled = !uiState.isSubmitting,
      onClick = {
        focusManager.clearFocus()
        onSubmitSignUp()
      },
      modifier = Modifier.testTag("signup_submit_button"),
    )

    Spacer(modifier = Modifier.height(8.dp))

    TextButton(
      onClick = onGoLogin,
      modifier = Modifier.align(Alignment.CenterHorizontally).height(48.dp).testTag("go_login_button"),
    ) {
      Text(
        text = stringResource(R.string.action_switch_to_login),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun RoleChoiceCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor =
    if (selected) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
  val bgColor =
    if (selected) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)

  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = bgColor,
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun PasswordStrengthIndicator(
  policy: PasswordPolicyCheck,
  modifier: Modifier = Modifier,
) {
  val (labelRes, barColor) =
    when (policy.strength) {
      PasswordStrength.WEAK -> R.string.strength_weak to MaterialTheme.colorScheme.error
      PasswordStrength.FAIR -> R.string.strength_fair to WarningAmber
      PasswordStrength.GOOD -> R.string.strength_good to GoldPrimary
      PasswordStrength.STRONG -> R.string.strength_strong to SuccessGreen
    }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      repeat(4) { index ->
        val active = index < policy.strength.score
        Box(
          modifier =
            Modifier.weight(1f)
              .height(5.dp)
              .clip(CircleShape)
              .background(
                if (active) barColor
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
              )
        )
      }
    }
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = stringResource(R.string.password_strength_label, stringResource(labelRes)),
      style = MaterialTheme.typography.labelMedium,
      color = barColor,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      RuleChip(stringResource(R.string.rule_min_length), policy.hasMinLength, Modifier.weight(1f))
      RuleChip(stringResource(R.string.rule_uppercase), policy.hasUppercase, Modifier.weight(1f))
      RuleChip(stringResource(R.string.rule_lowercase), policy.hasLowercase, Modifier.weight(1f))
      RuleChip(stringResource(R.string.rule_digit), policy.hasDigit, Modifier.weight(1f))
    }
  }
}

@Composable
private fun RuleChip(label: String, met: Boolean, modifier: Modifier = Modifier) {
  val bg =
    if (met) SuccessGreen.copy(alpha = 0.14f)
    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
  val fg = if (met) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
  Box(
    modifier = modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(vertical = 5.dp, horizontal = 2.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      maxLines = 1,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun RememberMeRow(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  enabled: Boolean,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .height(48.dp)
        .clip(RoundedCornerShape(12.dp))
        .clickable(enabled = enabled) { onCheckedChange(!checked) }
        .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = stringResource(R.string.label_remember_me),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = ObsidianBg,
          checkedTrackColor = GoldBright,
        ),
      modifier = Modifier.testTag("remember_me_switch"),
    )
  }
}

@Composable
private fun PrimaryGoldButton(
  text: String,
  isLoading: Boolean,
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(14.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = GoldPrimary,
        contentColor = Color.White,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
    modifier = modifier.fillMaxWidth().height(52.dp),
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        color = Color.White,
        strokeWidth = 2.dp,
        modifier = Modifier.size(20.dp),
      )
    } else {
      Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
      )
    }
  }
}

@Composable
fun StatusBanner(
  text: String,
  isError: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  modifier: Modifier = Modifier,
) {
  val bg =
    if (isError) MaterialTheme.colorScheme.errorContainer
    else MaterialTheme.colorScheme.primaryContainer
  val fg =
    if (isError) MaterialTheme.colorScheme.onErrorContainer
    else MaterialTheme.colorScheme.onPrimaryContainer

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    color = bg,
    border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(18.dp),
      )
      Spacer(modifier = Modifier.width(10.dp))
      Text(text = text, style = MaterialTheme.typography.bodySmall, color = fg)
    }
  }
}

@Composable
fun authFieldColors() =
  OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    cursorColor = MaterialTheme.colorScheme.primary,
  )

@Composable
fun authErrorMessage(error: AuthError): String =
  when (error) {
    AuthError.InvalidName -> stringResource(R.string.error_invalid_name)
    AuthError.InvalidIdentifier -> stringResource(R.string.error_invalid_identifier)
    AuthError.WeakPassword -> stringResource(R.string.error_weak_password)
    AuthError.PasswordMismatch -> stringResource(R.string.error_password_mismatch)
    AuthError.AccountAlreadyExists -> stringResource(R.string.error_account_exists)
    AuthError.InvalidCredentials -> stringResource(R.string.error_invalid_credentials)
    is AuthError.AccountLocked -> stringResource(R.string.error_account_locked, error.remainingSeconds)
    AuthError.CurrentPasswordWrong -> stringResource(R.string.error_current_password_wrong)
    AuthError.SamePassword -> stringResource(R.string.error_same_password)
    AuthError.GenericFailure -> stringResource(R.string.error_generic_auth)
  }

@Composable
fun SessionCheckingScreen() {
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(WindowInsets.navigationBars),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Surface(
        modifier = Modifier.size(80.dp).border(1.5.dp, GoldBright, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF15161A),
      ) {
        Image(
          painter = painterResource(id = R.drawable.tc_launcher_icon_1798303198054),
          contentDescription = stringResource(R.string.brand_logo_desc),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      }
      Spacer(modifier = Modifier.height(20.dp))
      CircularProgressIndicator(color = GoldPrimary, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = stringResource(R.string.loading_session),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun GoogleSignInDividerAndButton(
  onAuthSuccess: () -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  var isLoading by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      HorizontalDivider(
        modifier = Modifier.weight(1f),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
      )
      Text(
        text = stringResource(R.string.auth_or_divider),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 12.dp),
      )
      HorizontalDivider(
        modifier = Modifier.weight(1f),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
      )
    }

    if (errorText != null) {
      StatusBanner(
        text = errorText!!,
        isError = true,
        icon = Icons.Outlined.ErrorOutline,
        modifier = Modifier.padding(bottom = 10.dp).testTag("google_auth_error_banner"),
      )
    }

    OutlinedButton(
      onClick = {
        errorText = null
        isLoading = true
        onGoogleSignInClicked(
          context = context,
          credentialManager = credentialManager,
          scope = scope,
          onAuthSuccess = {
            isLoading = false
            onAuthSuccess()
          },
          onAuthError = { msg ->
            isLoading = false
            errorText = msg
          },
          onAuthCancelled = { isLoading = false },
        )
      },
      enabled = !isLoading,
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
      modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_sign_in_button"),
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          modifier = Modifier.size(20.dp),
          color = GoldPrimary,
          strokeWidth = 2.dp,
        )
      } else {
        Icon(
          imageVector = Icons.Outlined.Cloud,
          contentDescription = null,
          tint = GoldPrimary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.action_sign_in_google),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}
