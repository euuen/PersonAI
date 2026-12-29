package com.euuen.personai

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.euuen.personai.ui.chat.CompletedThinking
import com.euuen.personai.ui.chat.StreamingAssistantCard
import com.euuen.personai.ui.theme.PersonAITheme
import org.junit.Rule
import org.junit.Test

class StreamingCardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun answerCollapsesPreviewAndLetsReaderReopenIt() {
        val answer = mutableStateOf("")
        val expanded = mutableStateOf(false)
        val preview = "**第一行**\n\n第二行\n\n第三行\n\n第四行\n\n第五行"
        compose.setContent { PersonAITheme {
            StreamingAssistantCard(answer.value, preview,
                if (answer.value.isEmpty()) null else CompletedThinking("可展开内容", 8000),
                expanded.value) { expanded.value = it }
        } }
        compose.onNodeWithText("第五行", substring = true).assertIsDisplayed()
        compose.onNodeWithText("思考过程").performClick()
        compose.onNodeWithText("第一行").assertIsDisplayed()
        compose.onNodeWithText("思考过程").performClick()
        compose.runOnIdle { answer.value = "最终回复" }
        compose.onNodeWithText("思考过程").assertDoesNotExist()
        compose.onNodeWithText("正在回复…").assertIsDisplayed()
        compose.onNodeWithText("可展开内容").assertDoesNotExist()
        compose.onNodeWithText("已思考（用时 8 秒）").performClick()
        compose.onNodeWithText("可展开内容").assertIsDisplayed()
        compose.onNodeWithText("已思考（用时 8 秒）").performClick()
        compose.onNodeWithText("可展开内容").assertDoesNotExist()
    }
}
