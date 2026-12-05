package com.inkandkin.lanchat.ui.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.inkandkin.lanchat.data.InkAndKinApiClient
import com.inkandkin.lanchat.data.createPersonaMobile
import com.inkandkin.lanchat.data.deletePersonaMobile
import com.inkandkin.lanchat.data.getPersonaDetail
import com.inkandkin.lanchat.data.performGraduationAction
import com.inkandkin.lanchat.data.triggerPersonaAnalysis
import com.inkandkin.lanchat.data.updatePersonaDetail
import com.inkandkin.lanchat.data.uploadPersonaMaterial
import com.inkandkin.lanchat.model.PersonaDetailResponseDto
import com.inkandkin.lanchat.ui.theme.LocalInkAndKinPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

private val EMOTION_OPTIONS = listOf(
    "warm" to "温柔暖意",
    "happy" to "轻快愉悦",
    "playful" to "俏皮灵动",
    "nostalgic" to "思念怀旧",
    "melancholy" to "微澜低落",
    "distant" to "安静克制"
)

private data class ProfileSectionFieldSpec(
    val sectionKey: String,
    val sectionTitle: String,
    val fields: List<Pair<String, String>>
)

private val PROFILE_SECTION_SPECS = listOf(
    ProfileSectionFieldSpec(
        sectionKey = "coreIdentity",
        sectionTitle = "核心画像",
        fields = listOf(
            "summary" to "核心人物概述",
            "identity" to "身份与职业背景",
            "dailyLife" to "日常生活与轨迹"
        )
    ),
    ProfileSectionFieldSpec(
        sectionKey = "personality",
        sectionTitle = "性格情感",
        fields = listOf(
            "traits" to "核心性格特质",
            "attachmentStyle" to "依恋模式",
            "loveLanguage" to "爱的语言",
            "conflictStyle" to "矛盾与和解方式"
        )
    ),
    ProfileSectionFieldSpec(
        sectionKey = "relationship",
        sectionTitle = "关系记忆",
        fields = listOf(
            "nickname" to "专属称呼",
            "feelingsForUser" to "对我的情感底色",
            "sharedMemories" to "共同重要回忆",
            "boundaries" to "关系分寸与边界"
        )
    ),
    ProfileSectionFieldSpec(
        sectionKey = "speakingStyle",
        sectionTitle = "说话方式",
        fields = listOf(
            "tone" to "语气节奏与质感",
            "habits" to "口头禅与表达习惯",
            "taboos" to "语言禁区（绝不说的话）"
        )
    ),
    ProfileSectionFieldSpec(
        sectionKey = "sourceMaterial",
        sectionTitle = "原著资料",
        fields = listOf(
            "worldSetting" to "世界观与时代设定",
            "canonFacts" to "核心人物事实锚点"
        )
    ),
    ProfileSectionFieldSpec(
        sectionKey = "behaviorPolicy",
        sectionTitle = "行为策略",
        fields = listOf(
            "initiative" to "主动关怀与推进节奏",
            "emotionalSupport" to "情绪承接策略",
            "specialRules" to "专属互动约定"
        )
    )
)

/**
 * 新建分身与导入聊天记录素材面板（对应网页端 Upload 页面）
 */
@Composable
fun CreatePersonaSheet(
    apiClient: InkAndKinApiClient,
    onDismiss: () -> Unit,
    onCreated: (Int) -> Unit,
    onToast: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var relationshipDesc by remember { mutableStateOf("") }
    var togetherFrom by remember { mutableStateOf("") }
    var nickname by remember { mutableStateOf("") }
    var personality by remember { mutableStateOf("") }
    var speakingStyle by remember { mutableStateOf("") }
    var memories by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedUri = uri
            pickedName = queryDisplayName(context, uri)
        }
    }

    StablePanel(title = "新建分身", onDismiss = onDismiss, dismissEnabled = !isSubmitting) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "可直接填写核心设定立即可聊，也可选择 TXT / CSV 聊天记录由电脑端 AI 自动蒸馏画像。",
                style = MaterialTheme.typography.labelMedium,
                color = palette.subtleText
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("角色姓名 *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = relationshipDesc,
                    onValueChange = { relationshipDesc = it },
                    label = { Text("彼此关系（如恋人/挚友）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("对我的称呼") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.85f)
                )
            }

            OutlinedTextField(
                value = togetherFrom,
                onValueChange = { togetherFrom = it },
                label = { Text("相识纪念日（可选，如 2024-05-20）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text("性格特质描述（可选）") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = speakingStyle,
                onValueChange = { speakingStyle = it },
                label = { Text("说话方式与语气习惯（可选）") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = memories,
                onValueChange = { memories = it },
                label = { Text("重要共同回忆（可选）") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // 聊天记录素材导入卡片
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = palette.cardBg,
                border = BorderStroke(0.8.dp, palette.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (pickedName.isNotBlank()) "已选素材：$pickedName" else "导入聊天记录文件（可选）",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                        Text(
                            text = "支持 .txt / .csv 聊天导出文件，上传后自动触发 AI 性格蒸馏",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.subtleText
                        )
                    }
                    OutlinedButton(
                        onClick = { fileLauncher.launch(arrayOf("text/*", "application/csv", "*/*")) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (pickedUri != null) "更换" else "选文件")
                    }
                }
            }

            Button(
                onClick = {
                    if (name.isBlank()) {
                        onToast("请先填写角色姓名")
                        return@Button
                    }
                    isSubmitting = true
                    scope.launch {
                        try {
                            val hasFile = pickedUri != null
                            val newId = apiClient.createPersonaMobile(
                                name = name,
                                relationshipDesc = relationshipDesc,
                                togetherFrom = togetherFrom,
                                personality = personality,
                                speakingStyle = speakingStyle,
                                nickname = nickname,
                                memories = memories,
                                quickReady = !hasFile
                            )
                            if (hasFile && newId > 0) {
                                val filePayload = readUriAsBase64(context, pickedUri!!)
                                if (filePayload != null) {
                                    val fType = if (pickedName.endsWith(".csv", ignoreCase = true)) "chat_csv" else "chat_txt"
                                    apiClient.uploadPersonaMaterial(
                                        personaId = newId,
                                        fileName = pickedName.ifBlank { "chat.txt" },
                                        fileType = fType,
                                        fileContentBase64 = filePayload.first,
                                        mimeType = filePayload.second
                                    )
                                    apiClient.triggerPersonaAnalysis(newId, useSkillEngine = false)
                                    onToast("已上传素材并启动后台 AI 解析，稍后刷新即可开聊")
                                }
                            } else {
                                onToast("已创建角色「${name.trim()}」")
                            }
                            onCreated(newId)
                        } catch (e: Exception) {
                            onToast(e.message ?: "创建分身失败")
                        } finally {
                            isSubmitting = false
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("正在创建并同步…")
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (pickedUri != null) "创建并启动 AI 蒸馏解析" else "立即创建并开始陪伴")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * 角色详情与六分区画像编辑器（对应网页端 PersonaEdit + 告别信管理）
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonaProfileEditorSheet(
    personaId: Int,
    apiClient: InkAndKinApiClient,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
    onToast: (String) -> Unit
) {
    val palette = LocalInkAndKinPalette.current
    val scope = rememberCoroutineScope()

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<PersonaDetailResponseDto?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var name by remember { mutableStateOf("") }
    var relationshipDesc by remember { mutableStateOf("") }
    var togetherFrom by remember { mutableStateOf("") }
    var emotionalState by remember { mutableStateOf("warm") }
    var llmProvider by remember { mutableStateOf("") }
    var sectionTab by remember { mutableIntStateOf(0) }
    val fieldValues = remember { mutableStateMapOf<String, String>() }
    var confirmDelete by remember { mutableStateOf(false) }
    var farewellPreview by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(personaId, reloadNonce) {
        isLoading = true
        loadError = null
        try {
            val loaded = apiClient.getPersonaDetail(personaId)
            detail = loaded
            name = loaded.persona.name
            relationshipDesc = loaded.persona.relationshipDesc.orEmpty()
            togetherFrom = loaded.persona.togetherFrom.orEmpty()
            emotionalState = loaded.persona.emotionalState ?: "warm"
            llmProvider = loaded.persona.llmProvider.orEmpty()
            farewellPreview = loaded.graduation?.farewellLetter ?: loaded.persona.farewellLetter

            val sections = loaded.profileSections
            PROFILE_SECTION_SPECS.forEach { spec ->
                val secObj = sections?.get(spec.sectionKey) as? JsonObject
                spec.fields.forEach { (fieldKey, _) ->
                    fieldValues["${spec.sectionKey}.$fieldKey"] = extractJsonFieldText(secObj?.get(fieldKey))
                }
            }
        } catch (e: Exception) {
            val msg = e.message ?: "读取分身画像失败"
            loadError = msg
            onToast(msg)
        } finally {
            isLoading = false
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除分身「$name」？") },
            text = { Text("删除后将移除该分身及其关联设定，此操作不可撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        scope.launch {
                            try {
                                apiClient.deletePersonaMobile(personaId)
                                onToast("已删除分身")
                                onDeleted()
                            } catch (e: Exception) {
                                onToast(e.message ?: "删除失败")
                            }
                        }
                    }
                ) {
                    Text("确认删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }

    StablePanel(
        title = "编辑人物画像",
        subtitle = detail?.intimacy?.let { "亲密度 ${it.score.toInt()} · ${it.level ?: "初识"}" },
        onDismiss = onDismiss,
        dismissEnabled = !isSaving
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirmDelete = true }) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("删除分身", color = MaterialTheme.colorScheme.error)
                }
            }

            if (isLoading) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            } else if (detail == null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = loadError ?: "未能读取该分身的完整画像，为防止误覆盖暂不开放编辑",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.subtleText
                    )
                    Button(
                        onClick = { reloadNonce++ },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("重新加载画像")
                    }
                }
            } else {
                // 基础资料卡片
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("基础身份与当前心境", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("角色名称") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = relationshipDesc,
                                onValueChange = { relationshipDesc = it },
                                label = { Text("彼此关系") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = togetherFrom,
                                onValueChange = { togetherFrom = it },
                                label = { Text("纪念起始日") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = llmProvider,
                            onValueChange = { llmProvider = it },
                            label = { Text("专属模型供应商（留空跟随全局默认）") },
                            placeholder = { Text("如 DeepSeek / Claude / OpenAI") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("当前情绪底色", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EMOTION_OPTIONS.forEach { (code, label) ->
                                FilterChip(
                                    selected = emotionalState == code,
                                    onClick = { emotionalState = code },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }

                // 六分区画像卡片
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.cardBg,
                    border = BorderStroke(0.8.dp, palette.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("六维深度人物画像", style = MaterialTheme.typography.titleMedium)
                        StablePanelNavigation(
                            items = PROFILE_SECTION_SPECS.indices.toList(),
                            selected = sectionTab,
                            label = { PROFILE_SECTION_SPECS[it].sectionTitle },
                            onSelect = { sectionTab = it },
                            pickerLabel = "画像分区"
                        )

                        val activeSpec = PROFILE_SECTION_SPECS[sectionTab]
                        activeSpec.fields.forEach { (fieldKey, fieldLabel) ->
                            val mapKey = "${activeSpec.sectionKey}.$fieldKey"
                            OutlinedTextField(
                                value = fieldValues[mapKey].orEmpty(),
                                onValueChange = { fieldValues[mapKey] = it },
                                label = { Text(fieldLabel) },
                                minLines = 2,
                                maxLines = 6,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 告别信 / 唤醒区（当已存在告别信或毕业状态时展示）
                if (!farewellPreview.isNullOrBlank() || detail?.persona?.graduationStatus == "graduated") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.scenePaperBg,
                        border = BorderStroke(0.8.dp, palette.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("告别信留档", style = MaterialTheme.typography.titleMedium)
                            if (!farewellPreview.isNullOrBlank()) {
                                Text(
                                    text = farewellPreview!!,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.narrationText
                                )
                            }
                            if (detail?.persona?.graduationStatus == "graduated") {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                apiClient.performGraduationAction(personaId, "awaken")
                                                onToast("已重新唤醒该分身")
                                                onSaved()
                                            }.onFailure { onToast(it.message ?: "唤醒失败") }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("重新唤醒分身继续陪伴")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.cardBorder)

                Button(
                    onClick = {
                        if (name.isBlank()) {
                            onToast("角色名称不能为空")
                            return@Button
                        }
                        isSaving = true
                        scope.launch {
                            try {
                                val baseSections = detail?.profileSections
                                val builtSections = buildJsonObject {
                                    PROFILE_SECTION_SPECS.forEach { spec ->
                                        val prevSec = baseSections?.get(spec.sectionKey) as? JsonObject
                                        put(spec.sectionKey, buildJsonObject {
                                            prevSec?.forEach { (k, v) -> put(k, v) }
                                            spec.fields.forEach { (fieldKey, _) ->
                                                put(fieldKey, fieldValues["${spec.sectionKey}.$fieldKey"].orEmpty().trim())
                                            }
                                        })
                                    }
                                }
                                apiClient.updatePersonaDetail(
                                    personaId = personaId,
                                    name = name,
                                    relationshipDesc = relationshipDesc,
                                    togetherFrom = togetherFrom,
                                    emotionalState = emotionalState,
                                    llmProvider = llmProvider.ifBlank { "default" },
                                    profileSections = builtSections
                                )
                                onToast("人物画像与设定已保存")
                                onSaved()
                            } catch (e: Exception) {
                                onToast(e.message ?: "保存失败")
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(if (isSaving) "保存中…" else "保存全部修改")
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

private fun extractJsonFieldText(el: JsonElement?): String {
    if (el == null) return ""
    return when (el) {
        is JsonPrimitive -> el.contentOrNull.orEmpty()
        is JsonArray -> el.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.joinToString("、")
        else -> el.toString()
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "chat.txt"
}

private suspend fun readUriAsBase64(context: Context, uri: Uri): Pair<String, String>? =
    withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri) ?: "text/plain"
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@runCatching null
            if (bytes.isEmpty()) return@runCatching null
            Base64.encodeToString(bytes, Base64.NO_WRAP) to mime
        }.getOrNull()
    }
