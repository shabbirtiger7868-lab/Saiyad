package com.example.workspace

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.auth.ActiveSessionInfo
import com.example.auth.AuthError
import com.example.auth.AuthenticatedSession
import com.example.auth.UserRole
import com.example.ui.auth.AccountSessionsSheet
import com.example.ui.cloud.CloudSyncSheet
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.SuccessGreen
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import org.json.JSONObject

private const val WORKSPACE_ORIGIN = "https://app.tannuconstruction.local/"
private const val WORKSPACE_HOST = "app.tannuconstruction.local"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WorkspaceScreen(
  session: AuthenticatedSession,
  activeSessions: List<ActiveSessionInfo>,
  sessionNotice: String?,
  isChangingPassword: Boolean,
  changePasswordError: AuthError?,
  changePasswordSuccess: Boolean,
  onRevokeSession: (Long, String) -> Unit,
  onSignOutCurrent: () -> Unit,
  onSignOutAll: () -> Unit,
  onChangePassword: (String, String, String) -> Unit,
  onResetChangePassword: () -> Unit,
  onClearNotice: () -> Unit,
  firebaseUser: FirebaseUser? = null,
  onSignOutGoogle: () -> Unit = {},
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  var showAccountSheet by remember { mutableStateOf(false) }
  var showCloudSheet by remember { mutableStateOf(false) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var assetError by remember { mutableStateOf(false) }
  var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
  val restoredReloadMsg = stringResource(R.string.msg_backup_restored_reloading)

  val filePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val callback = pendingFileCallback
      pendingFileCallback = null
      if (callback == null) return@rememberLauncherForActivityResult
      if (result.resultCode == Activity.RESULT_OK) {
        val data = result.data
        val uris =
          when {
            data?.clipData != null -> {
              val clip = data.clipData!!
              Array(clip.itemCount) { idx -> clip.getItemAt(idx).uri }
            }
            data?.data != null -> arrayOf(data.data!!)
            else -> emptyArray()
          }
        callback.onReceiveValue(uris)
      } else {
        callback.onReceiveValue(null)
      }
    }

  val workspaceHtml =
    remember(session.user.role, session.user.fullName) {
      runCatching {
        val raw =
          context.assets.open("tannu_construction.html").bufferedReader(Charsets.UTF_8).use {
            it.readText()
          }
        val roleLiteral = JSONObject.quote(session.user.role.code)
        val nameLiteral = JSONObject.quote(session.user.fullName)
        val injection = "<script>window.__TC_ROLE__=$roleLiteral;window.__TC_NAME__=$nameLiteral;</script>"
        if (raw.contains("<head>")) raw.replaceFirst("<head>", "<head>$injection")
        else "$injection$raw"
      }.getOrElse {
        assetError = true
        ""
      }
    }

  BackHandler {
    val wv = webViewRef
    if (wv != null && wv.canGoBack()) {
      wv.goBack()
    } else if (showAccountSheet) {
      showAccountSheet = false
    } else {
      // Delegate to system back exit when at root
      (context as? Activity)?.moveTaskToBack(true)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      pendingFileCallback?.onReceiveValue(null)
      pendingFileCallback = null
      webViewRef?.apply {
        stopLoading()
        removeJavascriptInterface("AndroidBridge")
        destroy()
      }
      webViewRef = null
    }
  }

  Scaffold(
    modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Image(
              painter = painterResource(id = R.drawable.tc_launcher_icon_1798303198054),
              contentDescription = stringResource(R.string.brand_logo_desc),
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.3.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                  imageVector = Icons.Outlined.Shield,
                  contentDescription = null,
                  tint = SuccessGreen,
                  modifier = Modifier.size(11.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text =
                    session.user.fullName +
                      " • " +
                      stringResource(
                        if (session.user.role == UserRole.ADMIN) R.string.role_admin
                        else R.string.role_employee
                      ),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { showCloudSheet = true },
              modifier = Modifier.testTag("open_cloud_sync_button"),
            ) {
              Icon(
                imageVector =
                  if (firebaseUser != null) Icons.Outlined.CloudDone
                  else Icons.Outlined.CloudUpload,
                contentDescription = stringResource(R.string.action_open_cloud_sync),
                tint =
                  if (firebaseUser != null) SuccessGreen
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp),
              )
            }

            IconButton(
              onClick = {
                if (workspaceHtml.isNotEmpty()) {
                  assetError = false
                  webViewRef?.loadDataWithBaseURL(
                    WORKSPACE_ORIGIN,
                    workspaceHtml,
                    "text/html",
                    "UTF-8",
                    null,
                  )
                }
              },
              modifier = Modifier.testTag("reload_workspace_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.action_reload_workspace),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
            }

            val initials =
              session.user.fullName
                .trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.take(1).uppercase() }
                .ifEmpty { "TC" }
            IconButton(
              onClick = { showAccountSheet = true },
              modifier = Modifier.testTag("open_account_sheet_button"),
            ) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(GoldPrimary),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = initials,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                )
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (assetError || workspaceHtml.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp),
          )
          Spacer(modifier = Modifier.height(12.dp))
          Text(
            text = stringResource(R.string.workspace_unavailable_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = stringResource(R.string.workspace_unavailable_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(16.dp))
          Button(onClick = { showAccountSheet = true }) {
            Text(stringResource(R.string.account_sheet_title))
          }
        }
      } else {
        AndroidView(
          modifier = Modifier.fillMaxSize().testTag("workspace_webview"),
          factory = { ctx ->
            WebView(ctx).apply {
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                @Suppress("DEPRECATION")
                allowFileAccessFromFileURLs = false
                @Suppress("DEPRECATION")
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                setSupportZoom(false)
                builtInZoomControls = false
                displayZoomControls = false
              }
              addJavascriptInterface(
                TannuAndroidBridge(
                  context = ctx.applicationContext,
                  onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                  onLogoutRequested = { showAccountSheet = true },
                ),
                "AndroidBridge",
              )
              webViewClient =
                object : WebViewClient() {
                  override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                  ): Boolean {
                    val uri = request?.url ?: return true
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme == "https" && uri.host.equals(WORKSPACE_HOST, ignoreCase = true)) {
                      return false
                    }
                    if (scheme in setOf("https", "tel", "mailto", "whatsapp")) {
                      runCatching {
                        ctx.startActivity(
                          Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                      }
                    }
                    return true
                  }

                  override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?,
                  ): Boolean {
                    webViewRef = null
                    assetError = true
                    return true
                  }
                }
              webChromeClient =
                object : WebChromeClient() {
                  override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?,
                  ): Boolean {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = filePathCallback
                    return try {
                      val intent =
                        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                          addCategory(Intent.CATEGORY_OPENABLE)
                          val accepts =
                            fileChooserParams?.acceptTypes?.filter { it.isNotBlank() }.orEmpty()
                          type = if (accepts.size == 1) accepts.first() else "*/*"
                          if (accepts.size > 1) {
                            putExtra(Intent.EXTRA_MIME_TYPES, accepts.toTypedArray())
                          }
                          putExtra(
                            Intent.EXTRA_ALLOW_MULTIPLE,
                            fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE,
                          )
                        }
                      filePickerLauncher.launch(intent)
                      true
                    } catch (_: Exception) {
                      pendingFileCallback?.onReceiveValue(null)
                      pendingFileCallback = null
                      false
                    }
                  }
                }
              loadDataWithBaseURL(WORKSPACE_ORIGIN, workspaceHtml, "text/html", "UTF-8", null)
              webViewRef = this
            }
          },
          update = { /* Keep WebView alive without reloading on unrelated recompositions */ },
        )
      }
    }
  }

  if (showAccountSheet) {
    AccountSessionsSheet(
      session = session,
      activeSessions = activeSessions,
      sessionNotice = sessionNotice,
      isChangingPassword = isChangingPassword,
      changePasswordError = changePasswordError,
      changePasswordSuccess = changePasswordSuccess,
      onDismiss = { showAccountSheet = false },
      onRevokeSession = onRevokeSession,
      onSignOutCurrent = {
        if (firebaseUser != null) onSignOutGoogle()
        onSignOutCurrent()
      },
      onSignOutAll = {
        if (firebaseUser != null) onSignOutGoogle()
        onSignOutAll()
      },
      onChangePassword = onChangePassword,
      onResetChangePassword = onResetChangePassword,
      onClearNotice = onClearNotice,
    )
  }

  if (showCloudSheet) {
    CloudSyncSheet(
      firebaseUser = firebaseUser,
      onRequestBackupPayload = { onPayload ->
        val wv = webViewRef
        if (wv == null) {
          onPayload("{}")
        } else {
          wv.evaluateJavascript("(function(){try{return localStorage.getItem('tc')||'{}';}catch(e){return '{}';}})()") { raw ->
            val unquoted =
              runCatching { JSONObject("{\"v\":$raw}").optString("v", "{}") }
                .getOrDefault("{}")
                .ifBlank { "{}" }
            onPayload(unquoted)
          }
        }
      },
      onRestoreBackupPayload = { payloadJson ->
        val quoted = JSONObject.quote(payloadJson)
        webViewRef?.evaluateJavascript(
          "(function(){try{localStorage.setItem('tc',$quoted);return 'ok';}catch(e){return 'err';}})()"
        ) {
          if (workspaceHtml.isNotEmpty()) {
            webViewRef?.loadDataWithBaseURL(
              WORKSPACE_ORIGIN,
              workspaceHtml,
              "text/html",
              "UTF-8",
              null,
            )
          }
          scope.launch { snackbarHostState.showSnackbar(restoredReloadMsg) }
        }
      },
      onDismiss = { showCloudSheet = false },
    )
  }
}
