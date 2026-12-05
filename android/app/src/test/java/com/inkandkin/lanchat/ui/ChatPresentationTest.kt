package com.inkandkin.lanchat.ui

import com.inkandkin.lanchat.model.ChatMessageItem
import com.inkandkin.lanchat.model.MobileMessageDto
import com.inkandkin.lanchat.model.MobileScenePartDto
import com.inkandkin.lanchat.model.PersonaSummaryDto
import org.junit.Assert.*
import org.junit.Test

class ChatPresentationTest {
    private fun item(id: Long, text: String, role: String = "assistant", scene: Boolean = false) =
        ChatMessageItem(MobileMessageDto(id = id, personaId = 1, role = role, content = text,
            mode = if (scene) "scene" else "daily", sceneId = if (scene) 2 else null))

    @Test fun structuredSceneSeparatesSelectedPersonaUserAndOtherSpeakers() {
        val persona = PersonaSummaryDto(1, "林舟", avatarUrl = "/uploads/p.png", sceneUserName = "宁安")
        val original = item(1, "原始正文", scene = true)
        val source = original.copy(dto = original.dto.copy(sceneParts = listOf(
            MobileScenePartDto("dialogue", "就放在这吧。", "林舟"),
            MobileScenePartDto("dialogue", "我来拿地图。", "宁安"),
            MobileScenePartDto("dialogue", "窗户已经关好了。", "阿禾"),
            MobileScenePartDto("dialogue", "再等一会儿。", "阿禾"),
            MobileScenePartDto("narration", "雨逐渐停了。", "不应显示"),
            MobileScenePartDto("unattributed", "有人应了一声。", "不应显示")
        )))
        val parts = ChatParagraphs.split(source)
        assertEquals(listOf(
            ChatSpeakerPlacement(ChatLane.LEFT, "林舟", true),
            ChatSpeakerPlacement(ChatLane.RIGHT, "宁安"),
            ChatSpeakerPlacement(ChatLane.RIGHT, "阿禾"),
            ChatSpeakerPlacement(ChatLane.RIGHT, "阿禾"),
            ChatSpeakerPlacement(ChatLane.CENTER),
            ChatSpeakerPlacement(ChatLane.CENTER)
        ), parts.map { it.speakerPlacement(persona, "帐号名") })
        assertFalse(parts[1].isDialogueContinuation(parts[0]))
        assertFalse(parts[2].isDialogueContinuation(parts[1]))
        assertTrue(parts[3].isDialogueContinuation(parts[2]))
        assertTrue(parts.all { it.source.dto.isAssistant && it.source.dto.content == "原始正文" })
        assertEquals(ChatLane.RIGHT, parts[0].speakerPlacement(persona.copy(name = "另一张卡"), null).lane)
    }

    @Test fun legacySceneLeavesUnsignedSpeechNeutralAndDoesNotConfuseNamesWithNarration() {
        val persona = PersonaSummaryDto(1, "林舟", sceneUserName = "宁安")
        val source = item(2, "林舟：“可以了。”\n阿禾：再等一等。\n【宁安在窗边看雨。】\n对白：我听见了。", scene = true)
        val parts = ChatParagraphs.split(source)
        assertEquals(listOf("“可以了。”", "再等一等。", "【宁安在窗边看雨。】", "对白：我听见了。"), parts.map { it.text })
        assertEquals(listOf(ChatLane.LEFT, ChatLane.RIGHT, ChatLane.CENTER, ChatLane.CENTER),
            parts.map { it.speakerPlacement(persona, null).lane })
        assertEquals(listOf("林舟", "阿禾", null, null), parts.map { it.speaker })
        assertTrue(parts.all { it.source.dto.content == source.dto.content })
        val inlineNarration = ChatParagraphs.split(item(21, "林舟：“看清【目录】了吗？”【他翻了一页。】", scene = true))
        assertEquals(listOf("“看清【目录】了吗？”", "【他翻了一页。】"), inlineNarration.map { it.text })
        assertEquals(listOf(ChatLane.LEFT, ChatLane.CENTER), inlineNarration.map { it.speakerPlacement(persona, null).lane })
    }

    @Test fun actualSceneUserKeepsNetworkRoleAndDailyMediaKeepsOriginalPresentation() {
        val persona = PersonaSummaryDto(1, "林舟", sceneUserName = "宁安")
        val userPart = ChatParagraphs.split(item(3, "阿禾：这段是我发的。", role = "user", scene = true)).single()
        assertTrue(userPart.source.dto.isUser)
        assertEquals(ChatPartKind.USER, userPart.kind)
        assertEquals(ChatSpeakerPlacement(ChatLane.RIGHT, "宁安"), userPart.speakerPlacement(persona, "帐号名"))
        val daily = item(4, "晚饭", scene = false)
        assertEquals(ChatSpeakerPlacement(ChatLane.LEFT, "林舟", true),
            ChatParagraphs.split(daily.copy(dto = daily.dto.copy(messageType = "voice"))).single().speakerPlacement(persona, null))
        val scene = item(4, "声音", scene = true)
        assertEquals(ChatSpeakerPlacement(ChatLane.LEFT, "林舟", true),
            ChatParagraphs.split(scene.copy(dto = scene.dto.copy(messageType = "voice"))).single().speakerPlacement(persona, null))
        assertEquals(ChatSpeakerPlacement(ChatLane.RIGHT),
            ChatParagraphs.split(scene.copy(dto = scene.dto.copy(role = "user", messageType = "image"))).single().speakerPlacement(persona, null))
        val malformed = item(5, "", scene = true)
        val oldServer = malformed.copy(dto = malformed.dto.copy(sceneParts = listOf(MobileScenePartDto("dialogue", "未署名"))))
        assertEquals(ChatSpeakerPlacement(ChatLane.CENTER), ChatParagraphs.split(oldServer).single().speakerPlacement(persona, null))
    }

    @Test fun sceneAttachmentsNeverFallBackToVisibleDialogue() {
        val prompt = "[[SCENE_PROMPT]]背景技术提示[[/SCENE_PROMPT]]"
        assertTrue(ChatParagraphs.split(item(6, prompt, scene = true)).isEmpty())
        val legacy = item(7, "阿禾：现在出发。$prompt", scene = true)
        assertEquals("现在出发。", ChatParagraphs.split(legacy).single().text)
        assertEquals("阿禾：现在出发。$prompt", legacy.dto.content)
        val explicitlyEmpty = legacy.copy(dto = legacy.dto.copy(sceneParts = emptyList()))
        assertTrue(ChatParagraphs.split(explicitlyEmpty).isEmpty())
    }

    @Test fun separatesNarrationAndSpokenQuotesInOrder() {
        val parts = ChatParagraphs.split(item(1, "她推开门。\n“我回来了。”\n他抬头微笑。", scene = true))
        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.DIALOGUE, ChatPartKind.NARRATION), parts.map { it.kind })
        assertEquals(listOf("她推开门。", "“我回来了。”", "他抬头微笑。"), parts.map { it.text })
    }
    @Test fun dailyUnquotedSpeechRemainsDialogue() {
        assertEquals(listOf(ChatPartKind.DIALOGUE, ChatPartKind.DIALOGUE),
            ChatParagraphs.split(item(1, "你吃饭了吗？\n我等你。" )).map { it.kind })
    }
    @Test fun bracketNarrationKeepsUnquotedSceneSpeechWithTheSpeaker() {
        val parts = ChatParagraphs.split(item(1, "【他推开门。】\n我回来了。\n【他放下包。】\n晚饭准备好了吗？", scene = true))
        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.DIALOGUE, ChatPartKind.NARRATION, ChatPartKind.DIALOGUE), parts.map { it.kind })
        assertEquals("我回来了。", parts[1].text)
    }
    @Test fun longBracketNarrationStaysInOneCardBetweenDialogueParagraphs() {
        val firstSpeech = "我看见车了。我们去门口等吧。"
        val narration = "【" + listOf(
            "门厅的灯亮起来，明晃晃地照着窗台上的几盆薄荷，雨点还沿着叶尖往下滴，窗外的青石路映出一长排模糊的灯影。",
            "林舟把搭在椅背上的外套取下来，摸了摸口袋里的钥匙，又回到桌边，把刚才摊开的地图折好，压在装零钱的小碟子底下。",
            "街口那辆车亮着双闪，隔着两扇窗也能听见雨刷来回刮过玻璃的轻响，林舟顺着车灯望过去，在拐角认出了司机的灰帽子。",
            "林舟拉开门，把立在门边的伞撑开，伞沿抖下前一场雨积的水珠，在门槛外的浅水里溅开几圈涟漪。"
        ).joinToString("") + "】"
        val lastSpeech = "路口有积水，靠右边走。"
        val parts = ChatParagraphs.split(item(1, "$firstSpeech\n\n$narration\n\n$lastSpeech", scene = true))

        assertTrue(narration.length > 160)
        assertEquals(listOf(ChatPartKind.DIALOGUE, ChatPartKind.NARRATION, ChatPartKind.DIALOGUE), parts.map { it.kind })
        assertEquals(listOf(firstSpeech, narration, lastSpeech), parts.map { it.text })
    }
    @Test fun adjacentExplicitSceneNarrationKeepsEachOriginalBracketBoundary() {
        val first = "【街口的灯亮了。】"
        val second = "【车开到门前。\n林舟拿上伞。】"
        val parts = ChatParagraphs.split(item(1, "$first$second", scene = true))

        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.NARRATION), parts.map { it.kind })
        assertEquals(listOf(first, second), parts.map { it.text })
    }
    @Test fun fragmentedSceneHistoryKeepsDialogueTransitionsAndOriginalContent() {
        val raw = "【林舟走到窗边】\n\n【抬起手】\n【推开窗】\n\n我在这里等车。你先进去吧。\n\n" +
            "【第二天清早】\n\n【林舟放好雨伞，】\n【转身走到桌边】\n【把地图摊平】"
        val source = item(1, raw, scene = true)
        val parts = ChatParagraphs.split(source)

        assertEquals(listOf(
            "【林舟走到窗边，抬起手推开窗。】",
            "我在这里等车。你先进去吧。",
            "【第二天清早】",
            "【林舟放好雨伞，转身走到桌边，把地图摊平。】"
        ), parts.map { it.text })
        assertEquals(listOf(
            ChatPartKind.NARRATION, ChatPartKind.DIALOGUE, ChatPartKind.NARRATION, ChatPartKind.NARRATION
        ), parts.map { it.kind })
        parts.forEach { assertSame(source, it.source) }
        assertEquals(raw, source.dto.content)
    }
    @Test fun sceneHistoryWithHundredsOfFragmentsShowsBoundedNaturalParagraphs() {
        val descriptions = listOf("走到石阶旁", "听见雨落下来", "手扶着潮湿的扶栏", "脚边亮着一盏灯")
        val fragments = List(315) { descriptions[it % descriptions.size] }
        val raw = fragments.mapIndexed { index, text -> (if (index % 2 == 0) "\n\n" else "") + "【$text】" }
            .joinToString("").trim()
        val parts = ChatParagraphs.split(item(1, raw, scene = true))

        assertTrue(parts.size in 11..24)
        assertTrue(parts.all { it.kind == ChatPartKind.NARRATION && it.text.endsWith("。】") && it.text.length <= 152 })
        assertEquals(fragments.joinToString(""), parts.joinToString("") { it.text }.replace(Regex("[【】，。]"), ""))
        val merged = SceneNarration.mergeFragments(raw)
        assertEquals(merged, SceneNarration.mergeFragments(merged))
    }
    @Test fun narrationCompatibilityLeavesQuotedDialogueMarkersAndDailyMessagesIntact() {
        val quoted = "“请念出【灰瓦】【小门】【铜环】的标签。”"
        val attachment = "[[SCENE_PROMPT]]\n【石阶湿滑】【墙面发亮】【屋里透着暖光】\n[[/SCENE_PROMPT]]"
        val raw = "【林舟走到窗边】\n【抬起手】\n【推开窗】"

        assertEquals(quoted, ChatParagraphs.split(item(1, quoted, scene = true)).single().text)
        assertEquals(attachment, SceneNarration.mergeFragments(attachment))
        assertEquals(raw.split("\n"), ChatParagraphs.split(item(1, raw)).map { it.text })
    }
    @Test fun quotesInsideNarrationDoNotConsumeTheFollowingUnquotedSpeech() {
        val parts = ChatParagraphs.split(item(1, "【他听见“开门”的声音。】\n我来帮你。", scene = true))
        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.DIALOGUE), parts.map { it.kind })
    }
    @Test fun sceneModeAloneDoesNotHideTheSpeakerAvatar() {
        assertEquals(ChatPartKind.DIALOGUE, ChatParagraphs.split(item(1, "今天过得怎么样？", scene = true)).single().kind)
    }
    @Test fun supportedQuotationStylesKeepSpokenText() {
        for (quote in listOf("‘我回来了。’", "「我回来了。」", "『我回来了。』", "＂我回来了。＂")) {
            assertEquals(ChatPartKind.DIALOGUE, ChatParagraphs.split(item(1, quote, scene = true)).single().kind)
        }
    }
    @Test fun explicitNarrationAndSpeechLabelsRemainDistinct() {
        val parts = ChatParagraphs.split(item(1, "旁白：他放下包。\n台词：我回来了。", scene = true))
        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.DIALOGUE), parts.map { it.kind })
    }
    @Test fun inlineQuotedWordInSceneSpeechDoesNotHideTheSpeaker() {
        val parts = ChatParagraphs.split(item(1, "你说的“明天”是周五吗？", scene = true))
        assertEquals(ChatPartKind.DIALOGUE, parts.single().kind)
        assertEquals("你说的“明天”是周五吗？", parts.single().text)
    }
    @Test fun nestedNarrationKeepsItsInnerQuotesInsideTheNarration() {
        val text = "【纸上印着【提示】和“晚安”。】\n早点休息。"
        val parts = ChatParagraphs.split(item(1, text, scene = true))
        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.DIALOGUE), parts.map { it.kind })
        assertEquals("【纸上印着【提示】和“晚安”。】", parts.first().text)
    }
    @Test fun markedActionsAreNarration() {
        val parts = ChatParagraphs.split(item(1, "*轻轻挥手*你好。（笑）"))
        assertEquals(listOf(ChatPartKind.NARRATION, ChatPartKind.DIALOGUE, ChatPartKind.NARRATION), parts.map { it.kind })
        assertEquals("轻轻挥手", parts.first().text)
    }
    @Test fun bracketsInsideSpokenQuotesStayWithTheSpeaker() {
        val text = "“去看【提示】再回来。”"
        val part = ChatParagraphs.split(item(1, text, scene = true)).single()
        assertEquals(ChatPartKind.DIALOGUE, part.kind)
        assertEquals(text, part.text)
    }
    @Test fun unclosedNarrationDoesNotConsumeFollowingSpeech() {
        val parts = ChatParagraphs.split(item(1, "【他摆了摆手。\n我去开门。", scene = true))
        assertTrue(parts.all { it.kind == ChatPartKind.DIALOGUE })
        assertEquals("我去开门。", parts.last().text)
    }
    @Test fun inlineQuotedWordRemainsDialogueAfterStandaloneQuotedParagraph() {
        val parts = ChatParagraphs.split(item(1, "“我记得。”\n你说的“明天”是周五吗？", scene = true))
        assertEquals(listOf(ChatPartKind.DIALOGUE, ChatPartKind.DIALOGUE), parts.map { it.kind })
        assertEquals("你说的“明天”是周五吗？", parts.last().text)
    }
    @Test fun quotingAWordInDailySpeechDoesNotTurnSurroundingSpeechIntoNarration() {
        val parts = ChatParagraphs.split(item(1, "你说的“明天”是周五吗？"))
        assertTrue(parts.all { it.kind == ChatPartKind.DIALOGUE })
        assertEquals("你说的“明天”是周五吗？", parts.joinToString("") { it.text })
    }
    @Test fun userMessageAndMediaAreNeverSplit() {
        assertEquals(1, ChatParagraphs.split(item(-1, "一\n二", role = "user")).size)
        val voice = item(2, "一\n二").let { it.copy(dto = it.dto.copy(messageType = "voice")) }
        assertEquals(ChatPartKind.MEDIA, ChatParagraphs.split(voice).single().kind)
    }
    @Test fun longParagraphOnlySplitsAtSentenceBoundaryWithoutLosingPunctuation() {
        val text = "！？" + "这是完整的一句话。".repeat(35) + "😊"
        val parts = ChatParagraphs.split(item(1, text))
        assertTrue(parts.size > 1)
        assertEquals(text, parts.joinToString("") { it.text })
    }
    @Test fun originalSourceSurvivesEveryDisplayPartForQuoting() {
        val source = item(10, "旁白。\n“台词。”", scene = true)
        ChatParagraphs.split(source).forEach { assertSame(source, it.source) }
    }
    @Test fun mathematicalOperatorsAndFunctionArgumentsAreNotActions() {
        for (text in listOf("2 * 3 * 4 = 24", "2*3*4 = 24", "f(x) = g(x)", "an example (in English)")) {
            val parts = ChatParagraphs.split(item(1, text))
            assertEquals(text, parts.single().text)
            assertEquals(ChatPartKind.DIALOGUE, parts.single().kind)
        }
    }
    @Test fun openingHistoryIsImmediateAndNeverAnimated() {
        val queue = ChatRevealQueue()
        queue.update(listOf(item(10, "一\n二\n三")), true)
        assertEquals(3, queue.visible().size); assertFalse(queue.hasPending())
        assertFalse(queue.claimAnimation("10:0"))
    }
    @Test fun newReplyRevealsOneParagraphAtATime() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        queue.update(listOf(item(10, "一\n二\n三")), true)
        assertTrue(queue.visible().isEmpty())
        assertTrue(queue.revealNext(0)); assertEquals(1, queue.visible().size)
        assertFalse(queue.revealNext(100)); assertEquals(1, queue.visible().size)
        assertTrue(queue.revealNext(850)); assertEquals(2, queue.visible().size)
    }
    @Test fun arrivalOfAnotherMessageDoesNotRestartOrBypassPacing() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        queue.update(listOf(item(10, "一\n二")), true); queue.revealNext(0)
        queue.update(listOf(item(10, "一\n二"), item(11, "三")), true)
        assertFalse(queue.revealNext(200)); assertEquals(650L, queue.waitMillis(200))
        queue.revealNext(850); assertEquals(listOf("一", "二"), queue.visible().map { it.text })
        queue.revealNext(1700); assertEquals(listOf("一", "二", "三"), queue.visible().map { it.text })
    }
    @Test fun userMessagesNeverWaitForTheAssistantQueue() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        queue.update(listOf(item(10, "一\n二"), item(-1, "我的消息", "user")), true)
        assertEquals(listOf("我的消息"), queue.visible().map { it.text })
    }
    @Test fun recallRemovesQueuedPartsBeforeTheyCanAppear() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        queue.update(listOf(item(10, "一\n二")), true); queue.revealNext(0)
        queue.update(emptyList(), true)
        assertFalse(queue.hasPending()); assertFalse(queue.revealNext(1000)); assertTrue(queue.visible().isEmpty())
    }
    @Test fun loadingOlderHistoryDoesNotReplayIt() {
        val queue = ChatRevealQueue(); queue.update(listOf(item(10, "已读")), true)
        queue.update(listOf(item(5, "更早\n的消息"), item(10, "已读")), true)
        assertEquals(3, queue.visible().size); assertFalse(queue.hasPending())
    }
    @Test fun historyRefreshKeepsRevealedParagraphsAndQueuedRemainder() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        val items = listOf(item(10, "一\n二"))
        queue.update(items, true); queue.revealNext(0); queue.update(items, true)
        assertEquals(1, queue.visible().size); assertTrue(queue.hasPending())
    }
    @Test fun animationTicketIsConsumedOnlyOnce() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        queue.update(listOf(item(10, "一")), true); queue.revealNext(0)
        assertTrue(queue.claimAnimation("10:0")); assertFalse(queue.claimAnimation("10:0"))
    }
    @Test fun historyLoadingWaitsForBaselineWithoutReplayingCachedMessages() {
        val queue = ChatRevealQueue(); queue.update(listOf(item(5, "缓存")), false)
        queue.update(listOf(item(5, "缓存"), item(10, "补齐历史")), true)
        assertEquals(2, queue.visible().size); assertFalse(queue.hasPending())
    }
    @Test fun outOfOrderNewRepliesRemainQueuedBeyondTheInitialHistoryBoundary() {
        val queue = ChatRevealQueue(); queue.update(listOf(item(5, "历史")), true)
        queue.update(listOf(item(5, "历史"), item(11, "后到")), true)
        queue.update(listOf(item(5, "历史"), item(10, "前一段"), item(11, "后到")), true)
        queue.revealNext(0)
        assertEquals(listOf("历史", "前一段"), queue.visible().map { it.text })
    }
    @Test fun backgroundAndSyncedMessagesShowImmediatelyWithoutSlowReveal() {
        val queue = ChatRevealQueue(); queue.update(listOf(item(5, "历史")), true)
        queue.update(listOf(item(5, "历史"), item(10, "后台第一段\n后台第二段")), true, immediateIds = setOf(10L))
        assertEquals(listOf("历史", "后台第一段", "后台第二段"), queue.visible().map { it.text })
        assertFalse(queue.hasPending())
        assertFalse(queue.claimAnimation("10:0"))
    }
    @Test fun flushImmediateAndFlushAllRevealQueuedPartsWithoutAnimation() {
        val queue = ChatRevealQueue(); queue.update(emptyList(), true)
        queue.update(listOf(item(10, "一\n二\n三")), true)
        queue.revealNext(0)
        assertEquals(1, queue.visible().size)
        queue.flushAll()
        assertEquals(3, queue.visible().size)
        assertFalse(queue.hasPending())
        assertFalse(queue.claimAnimation("10:1"))
        queue.update(listOf(item(10, "一\n二\n三"), item(11, "后台新段一\n后台新段二")), true, flushImmediate = true)
        assertEquals(5, queue.visible().size)
        assertFalse(queue.hasPending())
    }
    @Test fun unclosedBracketDoesNotSwallowLaterValidNarration() {
        val parts = ChatParagraphs.split(item(1, "【未闭合开头\n我去开门。\n【他轻轻关上门。】\n进来吧。", scene = true))
        assertEquals(listOf(ChatPartKind.DIALOGUE, ChatPartKind.DIALOGUE, ChatPartKind.NARRATION, ChatPartKind.DIALOGUE), parts.map { it.kind })
        assertEquals("【他轻轻关上门。】", parts[2].text)
    }
}
