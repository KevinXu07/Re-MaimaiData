package com.kevinxu.remaidata.ui.scores

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.components.section
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Show
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LoginScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val focus = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()

    var username by rememberSaveable { mutableStateOf(settings.currentUser ?: settings.accounts.firstOrNull()?.username.orEmpty()) }
    var password by rememberSaveable {
        mutableStateOf(settings.accounts.firstOrNull { it.username == username }?.password.orEmpty())
    }
    var showPassword by remember { mutableStateOf(false) }
    var remember by rememberSaveable { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }

    fun submit() {
        if (username.isBlank() || password.isBlank()) {
            toaster.show("请输入用户名和密码")
            return
        }
        focus.clearFocus()
        loading = true
        scope.launch {
            graph.player.login(username, password, remember)
                .onSuccess {
                    toaster.show("登录成功")
                    navigator.pop()
                }
                .onFailure { toaster.show(it.message ?: "登录失败") }
            loading = false
        }
    }

    ListPage(title = "登录水鱼查分器", showBack = true) {
        item(key = "intro") {
            Text(
                text = "使用 diving-fish.com 的账号登录。登录后会同步你的成绩，用于 B50、谱面成绩与完成度统计。",
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        item(key = "form") {
            Card(Modifier.fillMaxWidth().padding(12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = username,
                        onValueChange = { username = it },
                        label = "用户名",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }),
                    )
                    TextField(
                        value = password,
                        onValueChange = { password = it },
                        label = "密码",
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }, modifier = Modifier.padding(end = 8.dp)) {
                                Icon(
                                    imageVector = if (showPassword) MiuixIcons.Hide else MiuixIcons.Show,
                                    contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        },
                    )
                }
                SwitchPreference(
                    checked = remember,
                    onCheckedChange = { remember = it },
                    title = "记住密码",
                    summary = "凭证过期时自动重新登录；密码仅保存在本机",
                )
            }
        }
        item(key = "submit") {
            Button(
                onClick = { if (!loading) submit() },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).height(52.dp),
            ) {
                AnimatedContent(
                    targetState = loading,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "loginButton",
                ) { busy ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (busy) {
                            InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onPrimary, size = 22.dp)
                        } else {
                            Text("登录", color = MiuixTheme.colorScheme.onPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
        item(key = "register") {
            Text(
                text = "还没有账号？前往 diving-fish.com 注册",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .clickableNoRipple { uriHandler.openUri("https://www.diving-fish.com/maimaidx/prober/") },
            )
        }
        if (settings.accounts.isNotEmpty()) {
            section(key = "accounts", title = "已保存的账号") {
                settings.accounts.forEach { account ->
                    ArrowPreference(
                        title = account.username,
                        summary = when {
                            account.username == settings.currentUser -> "当前账号"
                            account.password != null -> "已保存密码，点按即可登录"
                            else -> "点按填入用户名"
                        },
                        onClick = {
                            username = account.username
                            password = account.password.orEmpty()
                            if (account.password != null && account.username != settings.currentUser) submit()
                        },
                        endActions = {
                            Row {
                                IconButton(onClick = { graph.player.forgetAccount(account.username) }) {
                                    Icon(
                                        imageVector = MiuixIcons.Delete,
                                        contentDescription = "删除",
                                        modifier = Modifier.size(18.dp),
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                                Spacer(Modifier.size(4.dp))
                            }
                        },
                    )
                }
            }
        }
    }
}
