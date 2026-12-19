package ma.qallidi.hadir.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.domain.game.GameEngine
import ma.qallidi.hadir.domain.game.GameRules
import ma.qallidi.hadir.domain.game.GameState
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** v2 game state, recomputed from the whole history (DAT §2.4). Nothing is stored. */
@Singleton
class GameRepository @Inject constructor(
    private val history: HistoryRepository,
    private val presence: PresenceRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val zone: ZoneId,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<GameState> = combine(presence.firstDay, settings.settings) { first, s -> first to s.gameRules() }
        .distinctUntilChanged()
        .flatMapLatest { (first: LocalDate?, rules: GameRules) ->
            if (first == null) {
                flowOf(GameState.EMPTY)
            } else {
                val today = LocalDate.now(clock.withZone(zone))
                history.observe(minOf(first, today), today).map { GameEngine.compute(it, rules, today) }
            }
        }

    suspend fun current(): GameState = state.first()
}
