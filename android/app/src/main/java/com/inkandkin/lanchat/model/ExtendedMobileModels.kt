package com.inkandkin.lanchat.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 底部主导航五大功能区（对话页作为沉浸式全屏二级页独立覆盖）
 */
enum class MainHubTab(val title: String) {
    LOBBY("分身"),
    THEATER("剧场频道"),
    DIARY("日记洞察"),
    SETTINGS("设置中心")
}

@Serializable
data class LobbyStatsDto(
    val personaCount: Int = 0,
    val totalMessages: Int = 0,
    val totalMemories: Int = 0,
    val activeDays: Int = 0
)

@Serializable
data class LobbyOverviewDto(
    val ok: Boolean = true,
    val stats: LobbyStatsDto = LobbyStatsDto()
)

@Serializable
data class PersonaFileItemDto(
    val id: Int = 0,
    val fileType: String = "chat_txt",
    val originalName: String = "",
    val fileUrl: String? = null,
    val fileSize: Int = 0,
    val processStatus: String? = null
)

@Serializable
data class IntimacySummaryDto(
    val score: Double = 0.0,
    @Serializable(with = FlexibleNullableStringSerializer::class)
    val level: String? = "初识",
    @Serializable(with = FlexibleNullableStringSerializer::class)
    val nextLevel: String? = null,
    val nextThreshold: Double = 1000.0
)

@Serializable
data class GraduationStateDto(
    val eligible: Boolean = false,
    val status: String? = null,
    val reason: String? = null,
    val farewellLetter: String? = null
)

@Serializable
data class PersonaFullRecordDto(
    val id: Int = 0,
    val name: String = "",
    val avatarUrl: String? = null,
    val relationshipDesc: String? = null,
    val togetherFrom: String? = null,
    val togetherTo: String? = null,
    val emotionalState: String? = "warm",
    val intimacyScore: Double = 0.0,
    @Serializable(with = FlexibleNullableStringSerializer::class)
    val intimacyLevel: String? = "初识",
    val llmProvider: String? = null,
    val analysisStatus: String = "ready",
    val analysisProgress: Int = 100,
    val analysisMessage: String? = null,
    val graduationStatus: String? = null,
    val farewellLetter: String? = null,
    val personaData: JsonObject? = null
)

@Serializable
data class PersonaDetailResponseDto(
    val ok: Boolean = true,
    val persona: PersonaFullRecordDto = PersonaFullRecordDto(),
    val profileSections: JsonObject? = null,
    val runtimeState: JsonObject? = null,
    val files: List<PersonaFileItemDto> = emptyList(),
    val intimacy: IntimacySummaryDto? = null,
    val graduation: GraduationStateDto? = null
)

// ── 长期记忆与资料库 ──────────────────────────────────────────────────────────

@Serializable
data class MemoryCardDto(
    val id: Int = 0,
    val personaId: Int = 0,
    val title: String = "",
    val description: String? = null,
    val category: String = "memory",
    val memoryType: String = "relationship_event",
    val importance: Int = 3,
    val confidence: Int = 3,
    val emotion: String? = null,
    val date: String? = null,
    val status: String = "active",
    val source: String = "manual",
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val sceneId: Int? = null,
    val createdAt: String? = null
)

@Serializable
data class MemoriesListResponseDto(
    val ok: Boolean = true,
    val memories: List<MemoryCardDto> = emptyList()
)

@Serializable
data class ContextManageMessageDto(
    val id: Int = 0,
    val role: String = "user",
    val content: String = "",
    val messageType: String = "text",
    val createdAt: String? = null,
    val includedInContext: Boolean = true,
    val contextOverride: Boolean? = null,
    val excludedReason: String? = null
)

@Serializable
data class ContextMessagesResponseDto(
    val ok: Boolean = true,
    val messages: List<ContextManageMessageDto> = emptyList(),
    val startAfterMessageId: Int? = null
)

// ── 完整剧场场景 CRUD ────────────────────────────────────────────────────────

@Serializable
data class FullSceneDto(
    val id: Int = 0,
    val name: String = "",
    val icon: String? = "🎭",
    val description: String? = null,
    val systemPromptOverlay: String? = null,
    val personaIdentityOverride: String? = null,
    val userIdentityOverride: String? = null,
    val emotionalState: String? = null,
    val starters: List<String> = emptyList(),
    val contextSeed: String? = null,
    val continuationEnabled: Boolean = true,
    val sceneVisualBaseline: String? = null,
    val isBuiltin: Boolean = false
)

@Serializable
data class FullScenesListResponseDto(
    val ok: Boolean = true,
    val scenes: List<FullSceneDto> = emptyList()
)

// ── 角色生活频道（Roleplay） ──────────────────────────────────────────────────

@Serializable
data class RoleplayMemberDto(
    val personaId: Int = 0,
    val name: String = "",
    val avatarUrl: String? = null,
    val emotionalState: String? = null
)

@Serializable
data class RoleplayChannelDto(
    val id: Int = 0,
    val name: String = "",
    val description: String? = null,
    val scenePrompt: String? = null,
    val isActive: Boolean = true,
    val messageCount: Int = 0,
    val updatedAt: String? = null,
    val members: List<RoleplayMemberDto> = emptyList()
)

@Serializable
data class RoleplayMessageDto(
    val id: Int = 0,
    val channelId: Int = 0,
    @Serializable(with = FlexibleNullableIntSerializer::class)
    val personaId: Int? = null,
    val speakerName: String = "",
    val role: String = "assistant",
    val content: String = "",
    val innerThought: String? = null,
    val turnKind: String? = null,
    val emotionalState: String? = null,
    val contextInclusion: String? = null,
    val createdAt: String? = null
)

@Serializable
data class RoleplayChannelsResponseDto(
    val ok: Boolean = true,
    val channels: List<RoleplayChannelDto> = emptyList()
)

@Serializable
data class RoleplayChannelDetailResponseDto(
    val ok: Boolean = true,
    val channel: RoleplayChannelDto = RoleplayChannelDto(),
    val messages: List<RoleplayMessageDto> = emptyList()
)

@Serializable
data class RoleplayTurnResultDto(
    val spoken: Boolean = false,
    val cancelled: Boolean = false,
    val speakerName: String = "",
    val replyText: String = "",
    val innerThought: String? = null
)

@Serializable
data class RoleplayTickResponseDto(
    val ok: Boolean = true,
    val turn: RoleplayTurnResultDto = RoleplayTurnResultDto()
)

// ── 关系日记与情绪数据统计 ───────────────────────────────────────────────────

@Serializable
data class DiaryEntryDto(
    val id: Int = 0,
    val personaId: Int = 0,
    val personaName: String? = null,
    val date: String = "",
    val summary: String = "",
    val highlights: List<String> = emptyList(),
    val emotionalArc: List<String> = emptyList(),
    val quotes: List<String> = emptyList(),
    val reflection: String? = null,
    val messageCount: Int = 0,
    val createdAt: String? = null
)

@Serializable
data class DiaryListResponseDto(
    val ok: Boolean = true,
    val entries: List<DiaryEntryDto> = emptyList(),
    val missingDates: List<String> = emptyList()
)

@Serializable
data class AnalyticsStatsSummaryDto(
    val totalMessages: Int = 0,
    val userMessages: Int = 0,
    val assistantMessages: Int = 0,
    val activeDays: Int = 0,
    val avgMessagesPerDay: Double = 0.0,
    val totalMemories: Int = 0,
    val totalDiaries: Int = 0
)

@Serializable
data class DailyVolumePointDto(
    val date: String = "",
    val count: Int = 0,
    val userCount: Int = 0,
    val assistantCount: Int = 0
)

@Serializable
data class PersonaEngagementDto(
    val personaId: Int = 0,
    val name: String = "",
    val messageCount: Int = 0,
    val intimacyScore: Double = 0.0,
    @Serializable(with = FlexibleNullableStringSerializer::class)
    val intimacyLevel: String? = null
)

@Serializable
data class HourlyBucketDto(
    val hour: Int = 0,
    val count: Int = 0
)

@Serializable
data class AnalyticsOverviewBlockDto(
    val stats: AnalyticsStatsSummaryDto = AnalyticsStatsSummaryDto(),
    val messageVolume: List<DailyVolumePointDto> = emptyList(),
    val personaEngagement: List<PersonaEngagementDto> = emptyList(),
    val hourlyDistribution: List<HourlyBucketDto> = emptyList()
)

@Serializable
data class AnalyticsResponseDto(
    val ok: Boolean = true,
    val overview: AnalyticsOverviewBlockDto = AnalyticsOverviewBlockDto(),
    val emotionReport: JsonObject? = null,
    val intimacy: IntimacySummaryDto? = null
)

// ── AI 模型供应商、中转站、场景配图、QQ 绑定与账户 ───────────────────────────

@Serializable
data class AiRelayDto(
    val id: Int = 0,
    val relayName: String = "",
    val priority: Int = 5,
    val enabled: Boolean = true,
    val baseUrl: String? = null,
    val model: String? = null,
    val reasoningEffort: String? = null,
    val apiKeyConfigured: Boolean = false,
    val serviceTier: String? = null
)

@Serializable
data class AiProviderDto(
    val name: String = "",
    val configured: Boolean = false,
    val supportsModelList: Boolean = false,
    val supportsReasoningEffort: Boolean = false,
    val baseUrl: String? = null,
    val model: String? = null,
    val reasoningEffort: String? = null,
    val dynamicRouting: Boolean = false,
    val relays: List<AiRelayDto> = emptyList()
)

@Serializable
data class AiDefaultConfigDto(
    val providerName: String = "",
    val fallbackProvider: String? = null,
    val extraConfig: JsonObject? = null
)

@Serializable
data class SceneImageConfigSummaryDto(
    val enabled: Boolean = false,
    val priorityStrategy: String = "comfyui_first"
)

@Serializable
data class AiConfigOverviewDto(
    val ok: Boolean = true,
    val providers: List<AiProviderDto> = emptyList(),
    val defaultConfig: AiDefaultConfigDto? = null,
    val sceneImageConfig: SceneImageConfigSummaryDto? = null
)

@Serializable
data class QqBotStatusDto(
    val enabled: Boolean = false,
    val status: String = "disabled",
    val loggedInUser: String? = null,
    val baseUrl: String? = null,
    val lastError: String? = null
)

@Serializable
data class QqContactItemDto(
    val id: String = "",
    val name: String = "",
    val kind: String = "private",
    val lastMessageAt: String = "",
    val lastMessagePreview: String = ""
)

@Serializable
data class QqBindingItemDto(
    val id: Int = 0,
    val personaId: Int = 0,
    val wechatContactId: String = "",
    val wechatName: String? = null
)

@Serializable
data class QqOverviewResponseDto(
    val ok: Boolean = true,
    val status: QqBotStatusDto = QqBotStatusDto(),
    val recentContacts: List<QqContactItemDto> = emptyList(),
    val bindings: List<QqBindingItemDto> = emptyList()
)

@Serializable
data class AccountProfileDto(
    val id: Int = 0,
    val username: String = "",
    val name: String? = null,
    val email: String? = null,
    val role: String? = null
)

@Serializable
data class AccountOverviewResponseDto(
    val ok: Boolean = true,
    val profile: AccountProfileDto = AccountProfileDto(),
    val stats: JsonObject? = null
)
