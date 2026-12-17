package com.example.drishtijava.ui.face

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.drishtijava.R
import com.example.drishtijava.face.FaceProfile
import com.example.drishtijava.ui.components.CollapsingTopAppBar
import com.example.drishtijava.ui.components.DrishtiAnimatedDialog
import com.example.drishtijava.ui.components.DrishtiEmptyStateCard
import com.example.drishtijava.ui.components.DrishtiResponsiveContainer
import com.example.drishtijava.ui.components.DrishtiSectionCard
import com.example.drishtijava.ui.components.DrishtiSectionHeading
import com.example.drishtijava.ui.components.DynamicNotificationPill
import com.example.drishtijava.ui.components.FloatingCircleIconButton
import com.example.drishtijava.ui.components.PopupContent
import com.example.drishtijava.ui.components.expressiveEntrance
import com.example.drishtijava.ui.components.focusOutline
import com.example.drishtijava.ui.theme.DrishtiTheme
import com.example.drishtijava.ui.theme.LocalDrishtiSpacing
import com.example.drishtijava.ui.theme.profileBadgeShape
import com.example.drishtijava.ui.theme.segmentedGroupShape
import com.example.drishtijava.ui.theme.settingsRowContainerColor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun KnownPeopleScreen(
    uiState: KnownPeopleUiState,
    removedProfileEvents: Flow<String> = emptyFlow(),
    onBack: () -> Unit,
    onNameChanged: (String) -> Unit,
    onAddPersonClicked: () -> Unit,
    onConfirmConsent: (String) -> Unit,
    onDismissConsent: () -> Unit,
    onRequestDelete: (FaceProfile) -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit
) {
    val spacing = LocalDrishtiSpacing.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val backDesc = stringResource(R.string.back_to_settings)

    LaunchedEffect(removedProfileEvents) {
        removedProfileEvents.collect { removedName ->
            snackbarHostState.showSnackbar(
                context.getString(R.string.person_removed_snackbar, removedName)
            )
        }
    }

    val statusText = when (val status = uiState.status) {
        KnownPeopleStatus.Loading -> stringResource(R.string.loading_saved_people)
        KnownPeopleStatus.Checking -> stringResource(R.string.checking_saved_people)
        KnownPeopleStatus.Empty -> stringResource(R.string.no_known_people)
        KnownPeopleStatus.OneSaved -> stringResource(R.string.known_person_saved_one)
        is KnownPeopleStatus.ManySaved -> stringResource(R.string.known_people_saved_many, status.count)
        is KnownPeopleStatus.Error -> stringResource(status.messageRes)
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CollapsingTopAppBar(
                title = stringResource(R.string.known_people),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    FloatingCircleIconButton(
                        onClick = onBack,
                        elevation = false,
                        modifier = Modifier
                            .size(spacing.minTouchTarget)
                            .semantics { contentDescription = backDesc }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null
                        )
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                DynamicNotificationPill(snackbarData = data)
            }
        }
    ) { innerPadding ->
        DrishtiResponsiveContainer(modifier = Modifier.padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = spacing.lg, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.md)
            ) {
                item(key = "privacy_notice") {
                    DrishtiSectionCard(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.expressiveEntrance(0)
                    ) {
                        Column(
                            modifier = Modifier.padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.recognize_familiar_people),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.face_privacy_notice),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                item(key = "add_person_card") {
                    DrishtiSectionCard(
                        modifier = Modifier.expressiveEntrance(1)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md)
                        ) {
                            Text(
                                text = stringResource(R.string.add_a_person_heading),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.semantics { heading() }
                            )
                            val nameDesc = stringResource(R.string.person_name_description)
                            OutlinedTextField(
                                value = uiState.nameInput,
                                onValueChange = onNameChanged,
                                label = { Text(stringResource(R.string.person_name_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { onAddPersonClicked() }),
                                isError = uiState.nameErrorRes != null,
                                supportingText = uiState.nameErrorRes?.let { errorRes ->
                                    { Text(stringResource(errorRes)) }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = nameDesc }
                            )
                            Button(
                                onClick = onAddPersonClicked,
                                enabled = !uiState.isBusy,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = spacing.buttonHeight)
                            ) {
                                Icon(imageVector = Icons.Rounded.PersonAdd, contentDescription = null)
                                Spacer(Modifier.width(spacing.sm))
                                Text(stringResource(R.string.add_a_person))
                            }
                        }
                    }
                }

                item(key = "saved_heading") {
                    Column(
                        modifier = Modifier
                            .padding(top = spacing.xs)
                            .expressiveEntrance(2),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs)
                    ) {
                        DrishtiSectionHeading(
                            text = stringResource(R.string.saved_profiles_heading),
                            modifier = Modifier.padding(horizontal = 0.dp)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(horizontal = spacing.lg)
                                .semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    }
                }

                if (uiState.status == KnownPeopleStatus.Empty) {
                    item(key = "empty_card") {
                        DrishtiEmptyStateCard(
                            icon = Icons.Rounded.PersonAdd,
                            title = stringResource(R.string.known_people_empty_title),
                            message = stringResource(R.string.known_people_empty_body),
                            modifier = Modifier.expressiveEntrance(3)
                        )
                    }
                }

                itemsIndexed(
                    items = uiState.profiles,
                    key = { _, profile -> profile.id }
                ) { index, profile ->
                    val isFirst = index == 0
                    val isLast = index == uiState.profiles.lastIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val shape = segmentedGroupShape(
                        isFirst = isFirst,
                        isLast = isLast,
                        pressed = isPressed
                    )
                    val bgColor by animateColorAsState(
                        targetValue = MaterialTheme.colorScheme.settingsRowContainerColor(isPressed),
                        label = "profileRowBg"
                    )
                    val badgeShape = profileBadgeShape(profile.name)
                    val personAcc = stringResource(R.string.known_person_accessibility, profile.name)
                    val deleteDesc = stringResource(R.string.delete_person_description, profile.name)
                    val initial = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .clip(shape)
                            .background(bgColor)
                            .focusOutline(shape)
                            .padding(horizontal = spacing.lg, vertical = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(badgeShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (initial != null) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier
                                .weight(1f)
                                .semantics {
                                    heading()
                                    contentDescription = personAcc
                                }
                        )

                        FilledTonalIconButton(
                            onClick = { onRequestDelete(profile) },
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .size(spacing.minTouchTarget)
                                .focusOutline(CircleShape)
                                .semantics { contentDescription = deleteDesc }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(spacing.lg))
                }
            }
        }
    }

    PopupContent(uiState.pendingConsentName) { consentName ->
        DrishtiAnimatedDialog(
            visible = uiState.pendingConsentName != null,
            onDismissRequest = onDismissConsent
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.face_consent_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.face_consent_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismissConsent,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = { onConfirmConsent(consentName) },
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.i_have_consent))
                    }
                }
            }
        }
    }

    PopupContent(uiState.pendingDeleteProfile) { deleteProfile ->
        DrishtiAnimatedDialog(
            visible = uiState.pendingDeleteProfile != null,
            onDismissRequest = onDismissDelete
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.delete_person_title, deleteProfile.name),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.delete_profile_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismissDelete,
                        shapes = ButtonDefaults.shapes()
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = onConfirmDelete,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text(stringResource(R.string.delete))
                    }
                }
            }
        }
    }
}

@Preview(name = "Known People Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Known People Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Known People Large Font", showBackground = true, fontScale = 2.0f)
@Composable
private fun KnownPeopleScreenPreview() {
    DrishtiTheme {
        KnownPeopleScreen(
            uiState = KnownPeopleUiState(
                profiles = listOf(
                    FaceProfile("1", "Maya", emptyList()),
                    FaceProfile("2", "Arjun", emptyList())
                ),
                status = KnownPeopleStatus.ManySaved(2)
            ),
            onBack = {},
            onNameChanged = {},
            onAddPersonClicked = {},
            onConfirmConsent = {},
            onDismissConsent = {},
            onRequestDelete = {},
            onConfirmDelete = {},
            onDismissDelete = {}
        )
    }
}
