package id.alfiansyah.bingoal.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import id.alfiansyah.bingoal.AppModel
import id.alfiansyah.bingoal.Env
import id.alfiansyah.bingoal.data.Api
import id.alfiansyah.bingoal.data.Storage
import id.alfiansyah.bingoal.data.httpClient
import io.ktor.client.engine.HttpClientEngine

/** The screens, after the prototype's flow (minus its sensor missions). */
enum class Route {
    NAME, HOME, JOIN, LOBBY, BOARD,
    CREATE, MISSIONS, MASTER_LOBBY, DASHBOARD,
    BOOTH_ENTRY, BOOTH,
}

/** A plain back stack: the app has a handful of screens and no deep links. */
class Nav(private val stack: SnapshotStateList<Route>) {
    val current: Route get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun go(route: Route) {
        stack.add(route)
    }

    fun back() {
        if (canGoBack) stack.removeAt(stack.lastIndex)
    }

    /** Swaps the current screen, e.g. the lobby for the board once the game starts. */
    fun replace(route: Route) {
        stack[stack.lastIndex] = route
    }

    /** Replaces the whole stack, e.g. after joining a room the join screen shouldn't come back. */
    fun reset(vararg routes: Route) {
        stack.clear()
        stack.addAll(routes)
    }
}

/** [dataDir] is the app's private files directory, where [Storage] keeps its state; [engine] see [httpClient]. */
@Composable
fun App(dataDir: String, env: Env, engine: HttpClientEngine? = null) {
    val model = remember { AppModel(Storage(dataDir), env, Api(httpClient(env.apiUrl, engine))) }
    val nav = remember { Nav(mutableStateListOf(if (model.saved.me == null) Route.NAME else Route.HOME)) }
    val draft = remember { RoomDraft() }
    BingoalTheme(model.saved.appearance) {
        BackHandler(enabled = nav.canGoBack, onBack = nav::back)
        when (nav.current) {
            Route.NAME -> NameScreen(model, nav)
            Route.HOME -> HomeScreen(model, nav)
            Route.JOIN -> JoinScreen(model, nav)
            Route.LOBBY -> LobbyScreen(model, nav)
            Route.BOARD -> BoardScreen(model, nav)
            Route.CREATE -> CreateRoomScreen(draft, nav, demoRooms = model.env.demoRooms)
            Route.MISSIONS -> MissionsScreen(model, draft, nav)
            Route.MASTER_LOBBY -> MasterLobbyScreen(model, nav)
            Route.DASHBOARD -> DashboardScreen(model, nav)
            Route.BOOTH_ENTRY -> BoothEntryScreen(model, nav)
            Route.BOOTH -> BoothScreen(model, nav)
        }
    }
}
