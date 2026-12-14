package com.example.drivertest.ui.practice

import com.example.drivertest.data.local.entity.AnswerEntity
import com.example.drivertest.data.local.entity.QuestionEntity
import com.example.drivertest.data.model.PracticeQuestion
import com.example.drivertest.data.repository.QuestionRepository
import com.example.drivertest.data.repository.WrongQuestionRepository
import com.example.drivertest.ui.practice.practice_wrong_question.WrongQuestionViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WrongQuestionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() = Dispatchers.setMain(testDispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `removeAnsweredQuestions should keep questions answered wrong again`() =
        runTest(testDispatcher) {
            val questionRepository = mockk<QuestionRepository>()
            val wrongQuestionRepository = mockk<WrongQuestionRepository>(relaxed = true)
            coEvery { wrongQuestionRepository.getAllWrongQuestionIDs() } returns listOf(1, 2, 3)
            (1..3).forEach { id ->
                coEvery { questionRepository.getPracticeQuestion(id) } returns PracticeQuestion(
                    question = QuestionEntity(id, 2002, "Câu $id", null, false),
                    answers = listOf(
                        AnswerEntity(id * 10, id, "Đúng", true),
                        AnswerEntity(id * 10 + 1, id, "Sai", false)
                    ),
                    images = emptyList()
                )
            }
            val viewModel = WrongQuestionViewModel(questionRepository, wrongQuestionRepository)
            viewModel.loadQuestions()
            advanceUntilIdle()

            // Câu 1 đúng, câu 2 sai, câu 3 bỏ trống.
            viewModel.selectAnswer(0)
            viewModel.nextQuestion()
            viewModel.selectAnswer(1)
            viewModel.removeAnsweredQuestions {}
            advanceUntilIdle()

            coVerify(exactly = 1) { wrongQuestionRepository.removeWrongQuestions(listOf(1)) }
        }
}
