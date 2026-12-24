package com.kevinxu.remaidata.ui.scores

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Show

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
        if (loading) return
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

    SubPage("登录水鱼", maxWidth = FormWidth) {
        item(key = "form") {
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextInput(
                    value = username,
                    onValueChange = { username = it },
                    placeholder = "用户名",
                    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                )
                TextInput(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "密码",
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    trailing = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) MiuixIcons.Hide else MiuixIcons.Show,
                                contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                                tint = Mai.palette.sub,
                            )
                        }
                    },
                )
            }
        }
        item(key = "remember") {
            ToggleItem("记住密码", remember, { remember = it }, Modifier.padding(top = 8.dp), note = "登录过期后自动重新登录，密码加密存在本机")
        }
        item(key = "submit") {
            PrimaryButton("登录", ::submit, Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 12.dp), busy = loading)
        }
        item(key = "register") {
            TextAction(
                "去 diving-fish.com 注册",
                { uriHandler.openUri("https://www.diving-fish.com/maimaidx/prober/") },
                Modifier.padding(horizontal = PageMargin).padding(top = 6.dp),
                color = Mai.palette.sub,
            )
        }
        if (settings.accounts.isNotEmpty()) {
            item(key = "saved") {
                BlockTitle("保存的账号")
                Block(Modifier.animateContentSize()) {
                    settings.accounts.forEach { account ->
                        val current = account.username == settings.currentUser
                        LineItem(
                            title = account.username,
                            note = if (current) "正在使用" else null,
                            onClick = {
                                username = account.username
                                password = account.password.orEmpty()
                                if (account.password != null && !current) submit()
                            },
                        ) {
                            IconButton(onClick = { graph.player.forgetAccount(account.username) }, modifier = Modifier.offset(x = 11.dp)) {
                                Icon(MiuixIcons.Close, contentDescription = "删除账号 ${account.username}", Modifier.size(18.dp), tint = Mai.palette.sub)
                            }
                        }
                    }
                }
            }
        }
    }
}
