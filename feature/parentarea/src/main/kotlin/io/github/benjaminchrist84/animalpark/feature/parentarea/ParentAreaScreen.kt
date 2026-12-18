package io.github.benjaminchrist84.animalpark.feature.parentarea

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.benjaminchrist84.animalpark.core.designsystem.emoji
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.Dimens
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactHeight
import io.github.benjaminchrist84.animalpark.core.designsystem.theme.isCompactWidth
import io.github.benjaminchrist84.animalpark.core.i18n.LocalLanguage
import io.github.benjaminchrist84.animalpark.core.i18n.labelRes
import io.github.benjaminchrist84.animalpark.core.i18n.nameRes
import io.github.benjaminchrist84.animalpark.core.model.Profile
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.AnimalOverview
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.LastPlayed
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.MIN_STEP
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.formatDate
import io.github.benjaminchrist84.animalpark.feature.parentarea.logic.lastPlayed
import org.koin.compose.viewmodel.koinViewModel
import io.github.benjaminchrist84.animalpark.core.i18n.R as CoreR

/** The parent area, reached from the profile list behind the parent gate. [onBack] returns there. */
@Composable
fun ParentAreaRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: ParentAreaViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ParentAreaScreen(
        state = state,
        onBack = onBack,
        onChooseProfile = viewModel::chooseProfile,
        onChangeStep = viewModel::changeStep,
        onChallengeMode = viewModel::setChallengeMode,
        modifier = modifier,
    )
}

private val Wood = Color(0xFF8A5A2F)
private val WoodLight = Color(0xFFB07A45)
private val Card = Color(0xFFFFF8EA)
private val Muted = Color(0xFF5D6072)
private val MedalGold = Color(0xFF9A6C00)
private val IconBackground = Color(0xFFFFF1D6)
private val StandsBackground = Color(0xFFFFF7E6)
private val ChoiceBackground = Color(0xD9FFFAF0)
private val ClosedBrown = Color(0xFF8A5A33)

/** Wide enough for "Startstufe nach Alter" and "Stufe 10 von 10", so the buttons never move. */
private val STEP_TEXT_WIDTH = 150.dp

/**
 * The view of the parent area (web `ui/parentArea.js`): calmer and denser than the children's screens, but big
 * enough to tap on a phone. One child at a time; tabs switch between children when there are several.
 */
@Composable
internal fun ParentAreaScreen(
    state: ParentAreaUiState?,
    onBack: () -> Unit,
    onChooseProfile: (Profile) -> Unit,
    onChangeStep: (AnimalOverview, Int) -> Unit,
    modifier: Modifier = Modifier,
    onChallengeMode: (Boolean) -> Unit = {},
) {
    val compact = isCompactWidth() || isCompactHeight()
    Column(
        modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = if (compact) 12.dp else Dimens.ScreenPadding, vertical = if (compact) 8.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(onBack)
        if (state == null) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.parents_loading), style = MaterialTheme.typography.titleMedium)
            }
            return@Column
        }
        LazyColumn(
            Modifier
                .weight(1f)
                .widthIn(max = 860.dp)
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.profiles.size > 1) {
                item(key = "tabs") { ProfileTabs(state.profiles, state.profile, onChooseProfile) }
            }
            item(key = "child") { ChildHeader(state, onChallengeMode) }
            items(state.overview.animals, key = { it.animal.id }) { row ->
                AnimalRow(row, state, onChangeStep)
            }
        }
    }
}

@Composable
private fun TopBar(onBack: () -> Unit) {
    Row(
        Modifier
            .widthIn(max = 860.dp)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SmallSpacing),
    ) {
        OutlinedButton(onClick = onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text(stringResource(CoreR.string.form_back), maxLines = 1, softWrap = false)
        }
        val titleStyle = if (isCompactHeight()) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium
        // One line that shrinks on narrow phones, never broken inside the word.
        Text(
            stringResource(R.string.parents_title),
            modifier = Modifier.weight(1f),
            style = titleStyle,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = titleStyle.fontSize),
        )
        // Keeps the title centred where there is room for it.
        if (!isCompactWidth()) Box(Modifier.width(48.dp))
    }
}

/** One pill per child; the chosen one is framed in wood. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileTabs(profiles: List<Profile>, chosen: Profile, onChoose: (Profile) -> Unit) {
    val label = stringResource(R.string.parents_chooseChild)
    FlowRow(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        profiles.forEach { profile ->
            val selected = profile.id == chosen.id
            Surface(
                onClick = { onChoose(profile) },
                shape = CircleShape,
                color = if (selected) Card else Card.copy(alpha = 0.85f),
                border = BorderStroke(3.dp, if (selected) Wood else Wood.copy(alpha = 0.35f)),
                shadowElevation = if (selected) 3.dp else 0.dp,
                modifier = Modifier.defaultMinSize(minHeight = 52.dp).widthIn(max = 280.dp),
            ) {
                Row(
                    Modifier.padding(start = 6.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AvatarBadge(profile, size = 40)
                    Text(
                        profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AvatarBadge(profile: Profile, size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .background(IconBackground, CircleShape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(profile.avatar.emoji, fontSize = (size * 0.55f).sp)
    }
}

/** The child: name, age, when it last played, and what belongs to whom. */
@Composable
private fun ChildHeader(state: ParentAreaUiState, onChallengeMode: (Boolean) -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            AvatarBadge(state.profile, size = 64)
            Column(Modifier.weight(1f)) {
                Text(
                    state.profile.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.parents_age, state.age), style = MaterialTheme.typography.bodyLarge, color = Muted)
                Text(
                    stringResource(R.string.parents_lastPlayed, lastPlayedText(state.overview.lastPlayed, state)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Muted,
                )
            }
        }
        StandsChoice(state.stands, onChallengeMode)
        Text(
            stringResource(R.string.parents_hint, stringResource(state.profile.avatar.labelRes)),
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
    }
}

/**
 * Challenge mode (web `parents-stands`): do the stands open one by one or are all open? With the mode on, how many
 * are open; below, what the mode does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandsChoice(stands: ParentStands, onChallengeMode: (Boolean) -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StandsBackground,
        border = BorderStroke(2.dp, WoodLight),
        modifier = Modifier
            .padding(top = 16.dp)
            .fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                stringResource(R.string.parents_standsTitle),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .semantics { heading() },
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                StandsChoiceButton(stringResource(R.string.parents_standsGradual), stands.challengeMode) { onChallengeMode(true) }
                StandsChoiceButton(stringResource(R.string.parents_standsAll), !stands.challengeMode) { onChallengeMode(false) }
            }
            if (stands.challengeMode) {
                Text(
                    stringResource(R.string.parents_standsOpen, stands.open, stands.total),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Text(
                stringResource(R.string.parents_standsHint),
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** One choice of [StandsChoice]: the chosen one is filled, framed in wood and ticked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowScope.StandsChoiceButton(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Card else ChoiceBackground,
        border = BorderStroke(3.dp, if (selected) Wood else Wood.copy(alpha = 0.35f)),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = Modifier
            .weight(1f)
            .widthIn(min = 220.dp)
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = { if (!selected) onClick() }),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                (if (selected) "✓ " else "") + text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

/** One animal: icon, name, last played, stars and medal; the step with − and +, beside it or, on phones, under it. */
@Composable
private fun AnimalRow(row: AnimalOverview, state: ParentAreaUiState, onChangeStep: (AnimalOverview, Int) -> Unit) {
    val name = stringResource(row.animal.nameRes)
    val narrow = isCompactWidth()
    Panel {
        if (narrow) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimalIcon(row, size = 44)
                AnimalText(row, name, state, Modifier.weight(1f))
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Wood.copy(alpha = 0.2f))
            Stepper(row, name, onChangeStep, Modifier.fillMaxWidth(), fill = true)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimalIcon(row, size = 52)
                AnimalText(row, name, state, Modifier.weight(1f))
                Stepper(row, name, onChangeStep)
            }
        }
    }
}

@Composable
private fun AnimalIcon(row: AnimalOverview, size: Int) {
    Box(
        Modifier
            .size(size.dp)
            .background(IconBackground, CircleShape)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(row.animal.emoji, fontSize = (size * 0.55f).sp)
    }
}

@Composable
private fun AnimalText(row: AnimalOverview, name: String, state: ParentAreaUiState, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            stringResource(R.string.parents_lastPlayed, lastPlayedText(row.lastPlayed, state)),
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            val starsLabel = pluralStringResource(R.plurals.parents_starsLabel, row.stars, row.stars)
            Text(
                stringResource(R.string.parents_stars, row.stars),
                modifier = Modifier.semantics { contentDescription = starsLabel },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                if (row.medal) "🏅 " + stringResource(R.string.parents_medal) else stringResource(R.string.parents_noMedal),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (row.medal) FontWeight.Bold else FontWeight.Normal,
                color = if (row.medal) MedalGold else Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.animal in state.stands.closed) {
                Text(
                    stringResource(R.string.parents_standClosed),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ClosedBrown,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * − step +. The text keeps its width and both lines, and the note "start step" only fades, so nothing moves when
 * the step changes.
 */
@Composable
private fun Stepper(
    row: AnimalOverview,
    name: String,
    onChangeStep: (AnimalOverview, Int) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepButton("−", stringResource(R.string.parents_stepDown, name), enabled = row.step > MIN_STEP) { onChangeStep(row, -1) }
        Column(if (fill) Modifier.weight(1f) else Modifier.width(STEP_TEXT_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.parents_step, row.step, row.maxStep),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                stringResource(R.string.parents_startStep),
                modifier = Modifier.alpha(if (row.isStartStep) 1f else 0f),
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
        StepButton("+", stringResource(R.string.parents_stepUp, name), enabled = row.step < row.maxStep) { onChangeStep(row, +1) }
    }
}

@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = WoodLight,
            contentColor = Card,
            disabledContainerColor = WoodLight.copy(alpha = 0.3f),
            disabledContentColor = Card,
        ),
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = label },
    ) {
        Text(symbol, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Surface(shape = shape, color = Card, border = BorderStroke(3.dp, Wood), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { content() }
    }
}

/** "heute", "gestern", "vor 3 Tagen", "1. Dezember" (web `formatLastPlayed`). */
@Composable
private fun lastPlayedText(timestamp: Long?, state: ParentAreaUiState): String =
    when (val played = lastPlayed(timestamp, state.now, state.zone)) {
        LastPlayed.Never -> stringResource(R.string.parents_never)
        LastPlayed.Today -> stringResource(R.string.parents_today)
        LastPlayed.Yesterday -> stringResource(R.string.parents_yesterday)
        is LastPlayed.DaysAgo -> stringResource(R.string.parents_daysAgo, played.days)
        is LastPlayed.OnDate -> formatDate(played.date, played.withYear, LocalLanguage.current)
    }
