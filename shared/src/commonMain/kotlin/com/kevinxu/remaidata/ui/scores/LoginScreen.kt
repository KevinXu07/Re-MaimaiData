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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.local.Prober
import com.kevinxu.remaidata.data.local.SavedAccount
import com.kevinxu.remaidata.data.remote.LxnsApi
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Show

private const val DIVING_FISH_URL = "https://www.diving-fish.com/maimaidx/prober/"

@Composable
fun LoginScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val focus = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()

    val recent = remember { settings.currentAccount ?: settings.accounts.firstOrNull() }
    val recentFish = remember { recent?.takeIf { it.prober == Prober.DivingFish } ?: settings.accounts.firstOrNull { it.prober == Prober.DivingFish } }
    var prober by rememberSaveable { mutableStateOf(recent?.prober ?: Prober.DivingFish) }
    var username by rememberSaveable { mutableStateOf(recentFish?.username.orEmpty()) }
    var password by rememberSaveable { mutableStateOf(recentFish?.password.orEmpty()) }
    var key by rememberSaveable { mutableStateOf("") }
    var remember by rememberSaveable { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }

    fun signIn(prober: Prober, username: String, secret: String, remember: Boolean) {
        if (loading) return
        focus.clearFocus()
        loading = true
        scope.launch {
            graph.player.login(prober, username, secret, remember)
                .onSuccess {
                    toaster.show("登录成功")
                    navigator.pop()
                }
                .onFailure { toaster.show(it.message ?: "登录失败") }
            loading = false
        }
    }

    fun submit() = when (prober) {
        Prober.DivingFish ->
            if (username.isBlank() || password.isBlank()) toaster.show("请输入用户名和密码") else signIn(prober, username, password, remember)
        Prober.Lxns ->
            if (key.isBlank()) toaster.show("请粘贴密钥") else signIn(prober, "", key, remember)
    }

    fun use(account: SavedAccount) {
        val secret = account.password
        when {
            settings.isCurrent(account) -> navigator.pop()
            secret != null -> signIn(account.prober, account.username, secret, remember = true)
            else -> {
                prober = account.prober
                if (account.prober == Prober.DivingFish) {
                    username = account.username
                    password = ""
                }
            }
        }
    }

    SubPage("登录查分器", maxWidth = FormWidth) {
        item(key = "prober") {
            Row(Modifier.padding(horizontal = PageMargin).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Prober.entries.forEach { Choice(it.label, it == prober, { prober = it }, Modifier.weight(1f)) }
            }
        }
        item(key = "form") {
            Column(
                Modifier.animateContentSize().padding(horizontal = PageMargin).padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (prober) {
                    Prober.DivingFish -> {
                        TextInput(
                            value = username,
                            onValueChange = { username = it },
                            placeholder = "用户名",
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                        )
                        SecretInput(password, { password = it }, "密码", ::submit)
                    }
                    Prober.Lxns -> {
                        SecretInput(key, { key = it }, "个人 API 密钥", ::submit)
                        Text(
                            "在落雪网站的「账号详情」里生成密钥，复制后粘贴到这里。",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Mai.palette.sub,
                        )
                    }
                }
            }
        }
        item(key = "remember") {
            ToggleItem(
                title = if (prober == Prober.DivingFish) "记住密码" else "记住密钥",
                checked = remember,
                onChange = { remember = it },
                modifier = Modifier.padding(top = 8.dp),
                note = if (prober == Prober.DivingFish) "登录过期后自动重新登录，密码加密存在本机" else "切换账号时不用再粘贴，密钥加密存在本机",
            )
        }
        item(key = "submit") {
            PrimaryButton("登录", ::submit, Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 12.dp), busy = loading)
        }
        item(key = "website") {
            TextAction(
                if (prober == Prober.DivingFish) "去 diving-fish.com 注册" else "去 maimai.lxns.net 生成密钥",
                { uriHandler.openUri(if (prober == Prober.DivingFish) DIVING_FISH_URL else LxnsApi.KEY_URL) },
                Modifier.padding(horizontal = PageMargin).padding(top = 6.dp),
                color = Mai.palette.sub,
            )
        }
        if (settings.accounts.isNotEmpty()) {
            item(key = "saved") {
                BlockTitle("保存的账号")
                Block(Modifier.animateContentSize()) {
                    settings.accounts.forEach { account ->
                        LineItem(
                            title = account.label,
                            note = account.prober.label + if (settings.isCurrent(account)) "，正在使用" else "",
                            onClick = { use(account) },
                        ) {
                            IconButton(onClick = { graph.player.forgetAccount(account) }, modifier = Modifier.offset(x = 11.dp)) {
                                Icon(MiuixIcons.Close, contentDescription = "删除账号 ${account.label}", Modifier.size(18.dp), tint = Mai.palette.sub)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Input for something nobody else should read, with a switch to check what was typed. */
@Composable
private fun SecretInput(value: String, onValueChange: (String) -> Unit, placeholder: String, onDone: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    TextInput(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailing = {
            IconButton(onClick = { shown = !shown }) {
                Icon(
                    imageVector = if (shown) MiuixIcons.Hide else MiuixIcons.Show,
                    contentDescription = if (shown) "隐藏$placeholder" else "显示$placeholder",
                    tint = Mai.palette.sub,
                )
            }
        },
    )
}
