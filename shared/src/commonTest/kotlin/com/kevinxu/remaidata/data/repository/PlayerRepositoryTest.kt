package com.kevinxu.remaidata.data.repository

import com.kevinxu.remaidata.data.local.AppSettings
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.Prober
import com.kevinxu.remaidata.data.local.SavedAccount
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.COURSES
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.LookItem
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.data.remote.LxnsApi
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.data.song
import com.kevinxu.remaidata.platform.SecretStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val KEY = "a-key_of=mine"

private const val LXNS_PLAYER = """{"success":true,"code":200,"data":{"name":"ＲＥ　ｍａｉ！","rating":16130,"friend_code":888888888888888,
    "course_rank":23,"class_rank":25,"star":0,"trophy":{"id":-1,"name":"x","genre":"","color":"Rainbow"},"icon":{"id":409507,"name":"x","genre":"y"},"name_plate":{"id":6151,"name":"舞神"},"frame":null,"upload_time":"2025-08-17T13:54:36Z"}}"""

private const val LXNS_FRAMES = """{"frames":[
    {"id":1,"name":"a","genre":"デフォルト","release_date":"2019-12-05"},{"id":2,"name":"any","genre":"随机","release_date":"2019-12-05"},
    {"id":5,"name":"b","genre":"実績","release_date":"2023-06-08"},{"id":9,"name":"c","genre":"実績","release_date":"2023-06-08"},
    {"id":7,"name":"d","genre":"実績","release_date":"9999-01-01"}]}"""

private const val LXNS_PLATES = """{"plates":[{"id":6151,"name":"舞神","release_date":"2019-12-05"},{"id":6101,"name":"真極","release_date":"2019-12-05"}]}"""

private const val LXNS_SCORES = """{"success":true,"code":200,"data":[
    {"id":38,"song_name":"old","level":"13","level_index":1,"achievements":100.5,"fc":"fcp","fs":null,"dx_score":2000,"dx_star":3,
     "dx_rating":292.656,"rate":"sssp","type":"standard","play_time":null,"upload_time":"2025-01-01T00:00:00Z"},
    {"id":38,"song_name":"old","level":"14+","level_index":1,"achievements":99.5,"fc":null,"fs":"fsd","dx_score":2100,"dx_star":2,
     "dx_rating":306.5,"rate":"ssp","type":"dx","play_time":"2025-01-01T00:00:00Z","upload_time":"2025-01-01T00:00:00Z"},
    {"id":1999,"song_name":"just out","level":"14","level_index":3,"achievements":100.0,"fc":"ap","fs":"sync","dx_score":2500,"dx_star":5,
     "dx_rating":306.72,"rate":"sss","type":"dx","upload_time":"2025-01-01T00:00:00Z"},
    {"id":100123,"song_name":"[宴]party","level":"13?","level_index":0,"achievements":98.0,"fc":null,"fs":null,"dx_score":100,"dx_star":0,
     "dx_rating":0,"rate":"sp","type":"utage","upload_time":"2025-01-01T00:00:00Z"}]}"""

private const val FISH_RECORDS = """{"username":"me","nickname":"Me","rating":15000,"plate":"真极","additional_rating":15,"records":[
    {"achievements":100.1,"ds":13.0,"level_index":3,"song_id":38,"title":"old","type":"SD"}]}"""

class PlayerRepositoryTest {
    private class Secrets(var value: String? = null) : SecretStore {
        override fun read(): String? = value
        override fun write(value: String?): Boolean = true.also { this.value = value }
    }

    private val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "player-test-${Random.nextLong()}"
    private val files = FileStore(root)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val secrets = Secrets()
    private val settings = SettingsStore(files, secrets, scope)
    private val library = SongLibrary(listOf(song(38, 5.0, 13.0), song(10038, 5.0, 14.6, isNew = true), song(100123, 0.0)), "1")
    private val requests = mutableListOf<HttpRequestData>()

    init {
        FileSystem.SYSTEM.createDirectories(root)
    }

    @AfterTest
    fun cleanUp() = runTest {
        saved()
        FileSystem.SYSTEM.deleteRecursively(root)
    }

    private fun repository(answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): PlayerRepository {
        val client = HttpClient(MockEngine { request -> requests += request; answer(request) }) { install(ContentNegotiation) { json(AppJson) } }
        return PlayerRepository(MaimaiApi(client), LxnsApi(client), files, settings, MutableStateFlow(library))
    }

    private fun MockRequestHandleScope.lxns(request: HttpRequestData): HttpResponseData =
        if (request.headers["X-User-Token"] != KEY) {
            respond("""{"success":false,"code":401,"message":"unauthorized"}""", HttpStatusCode.Unauthorized)
        } else {
            respond(if (request.url.encodedPath.endsWith("/scores")) LXNS_SCORES else LXNS_PLAYER)
        }

    private fun MockRequestHandleScope.fish(request: HttpRequestData): HttpResponseData =
        if (request.url.encodedPath.endsWith("/login")) {
            respond("{}", headers = headersOf(HttpHeaders.SetCookie, "jwt_token=fish-token; Path=/"))
        } else {
            respond(FISH_RECORDS)
        }

    private fun MockRequestHandleScope.both(request: HttpRequestData) = if (request.url.host == "maimai.lxns.net") lxns(request) else fish(request)

    /** Settings are written in the background. */
    private suspend fun saved() = scope.coroutineContext.job.children.forEach { it.join() }

    @Test
    fun lxnsScoresBecomeRecords() = runTest {
        val players = repository { lxns(it) }
        players.login(Prober.Lxns, "", " $KEY\n", remember = true).getOrThrow()

        val data = assertNotNull(players.player.value).data
        assertEquals("RE mai!", data.profile.nickname)
        assertEquals(listOf(38, 10038, 11999, 100123), data.records.map { it.songId })
        // From the library where it has the chart, or else worked out from the rating.
        assertEquals(listOf(13.0, 14.6, 14.2, 0.0), data.records.map { it.ds })
        assertEquals(listOf("fcp", "", "ap", ""), data.records.map { it.fc })
        assertEquals(listOf("", "fsd", "sync", ""), data.records.map { it.fs })
        assertEquals("just out", data.records[2].title)
        assertEquals(292 + 306 + 307, Best50.from(data.records) { library.byId[it]?.isNew }.total)
        assertEquals(100.5, players.player.value?.record(38, 1)?.achievements)
        assertTrue(requests.all { it.url.toString().startsWith("https://maimai.lxns.net/api/v0/user/maimai/player") })
    }

    @Test
    fun theOutfitComesFromTheGameUntilOthersArePicked() = runTest {
        val players = repository { lxns(it) }
        players.login(Prober.Lxns, "", KEY, remember = true).getOrThrow()

        val game = assertNotNull(players.player.value).data.profile.outfit
        assertEquals(Outfit(plate = 6151, avatar = 409507, title = LookItem(-1, "x", color = "Rainbow"), course = 23, grade = 25), game)
        val picked = Outfit().with(Look.Board, LookItem(7)).with(Look.Avatar, LookItem(8))
        assertEquals(game.copy(board = 7, avatar = 8), picked.orElse(game))
        assertEquals(game, picked.with(Look.Board, null).with(Look.Avatar, null).orElse(game))
    }

    @Test
    fun platesAreFoundByTheNameDivingFishHasForThem() = runTest {
        val players = repository { if (it.url.encodedPath.endsWith("/plate/list")) respond(LXNS_PLATES) else fish(it) }
        players.login(Prober.DivingFish, "me", "pw", remember = true).getOrThrow()

        val outfit = assertNotNull(players.player.value).data.profile.outfit
        assertEquals(6101, outfit.plate)
        // The fifteenth without the 真传, for which only the game has a place.
        assertEquals("真五段", COURSES[outfit.course!!])
        assertNull(outfit.title)
    }

    @Test
    fun scoresArriveEvenIfThePlateCannotBeLookedUp() = runTest {
        val players = repository { if (it.url.host == "maimai.lxns.net") respondError(HttpStatusCode.InternalServerError) else fish(it) }
        players.login(Prober.DivingFish, "me", "pw", remember = true).getOrThrow()

        val data = assertNotNull(players.player.value).data
        assertEquals(1, data.records.size)
        assertNull(data.profile.outfit.plate)
    }

    @Test
    fun looksThatAreNotOutYetAreLeftOut() = runTest {
        val players = repository { respond(LXNS_FRAMES) }

        assertEquals(listOf(9, 5, 1), players.looks(Look.Board).map { it.id })
        players.looks(Look.Board)
        assertEquals(listOf("https://maimai.lxns.net/api/v0/maimai/frame/list"), requests.map { it.url.toString() })
    }

    @Test
    fun theKeyIsKeptButNotInTheFile() = runTest {
        repository { lxns(it) }.login(Prober.Lxns, "", KEY, remember = true).getOrThrow()
        saved()

        assertFalse(KEY in files.read(FileStore.SETTINGS).orEmpty())
        val reopened = SettingsStore(files, secrets, scope).apply { load() }.settings.value
        assertEquals(Prober.Lxns, reopened.prober)
        assertEquals(KEY, reopened.token)
        assertEquals(SavedAccount("888888888888888", KEY, Prober.Lxns, "RE mai!"), reopened.currentAccount)
    }

    @Test
    fun wrongKeysAreReportedAndChangeNothing() = runTest {
        val players = repository { both(it) }
        players.login(Prober.DivingFish, "me", "pw", remember = true).getOrThrow()
        val before = settings.settings.value

        assertEquals("落雪密钥无效，请检查或重新生成", players.login(Prober.Lxns, "", "wrong", remember = true).exceptionOrNull()?.message)
        val asked = requests.size
        assertEquals("密钥里有多余的字符，请重新复制", players.login(Prober.Lxns, "", "密钥 $KEY", remember = true).exceptionOrNull()?.message)
        assertEquals(asked, requests.size)
        assertEquals(before, settings.settings.value)
        assertEquals("Me", players.player.value?.data?.profile?.nickname)
    }

    @Test
    fun accountsOfBothProbersAreKeptSideBySide() = runTest {
        val players = repository { both(it) }
        players.login(Prober.DivingFish, "888888888888888", "pw", remember = true).getOrThrow()
        players.login(Prober.Lxns, "", KEY, remember = true).getOrThrow()
        saved()

        val accounts = SettingsStore(files, secrets, scope).apply { load() }.settings.value.accounts
        assertEquals(listOf(Prober.Lxns to KEY, Prober.DivingFish to "pw"), accounts.map { it.prober to it.password })

        players.forgetAccount(accounts.first())
        assertEquals(listOf(Prober.DivingFish), settings.settings.value.accounts.map { it.prober })
    }

    @Test
    fun aSyncThatOutlivesItsAccountIsDropped() = runTest {
        val gate = CompletableDeferred<Unit>()
        var hold = false
        val players = repository { request ->
            if (hold && request.url.host != "maimai.lxns.net") gate.await()
            both(request)
        }
        players.login(Prober.DivingFish, "me", "pw", remember = true).getOrThrow()
        hold = true
        val sync = launch { players.sync() }
        testScheduler.runCurrent()
        players.login(Prober.Lxns, "", KEY, remember = true).getOrThrow()
        gate.complete(Unit)
        sync.join()

        assertEquals("RE mai!", players.player.value?.data?.profile?.nickname)
        players.logout()
        assertNull(players.player.value)
    }

    @Test
    fun anExpiredSessionIsRenewedWithTheSavedPassword() = runTest {
        var expired = false
        val players = repository { request ->
            if (expired && request.url.encodedPath.endsWith("/records")) {
                expired = false
                respond("", HttpStatusCode.Forbidden)
            } else {
                fish(request)
            }
        }
        players.login(Prober.DivingFish, "me", "pw", remember = true).getOrThrow()
        expired = true
        players.sync().getOrThrow()

        // Besides these, LXNS is asked once for the plate.
        val asked = requests.filter { it.url.host != "maimai.lxns.net" }
        assertEquals(listOf("login", "records", "records", "login", "records"), asked.map { it.url.encodedPath.substringAfterLast('/') })
    }
}
