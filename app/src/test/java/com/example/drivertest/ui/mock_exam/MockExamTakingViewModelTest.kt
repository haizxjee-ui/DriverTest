package com.example.drivertest.ui.mock_exam

import android.os.SystemClock
import com.example.drivertest.data.local.dao.LicenseTypeDao
import com.example.drivertest.data.local.entity.AnswerEntity
import com.example.drivertest.data.local.entity.LicenseTypeEntity
import com.example.drivertest.data.local.entity.MockExamEntity
import com.example.drivertest.data.local.entity.QuestionEntity
import com.example.drivertest.data.model.MockExamQuestionData
import com.example.drivertest.data.repository.MockExamRepository
import com.example.drivertest.ui.mock_exam.mock_taking_exam.MockExamTakingViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MockExamTakingViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = mockk<MockExamRepository>()
    private val licenseTypeDao = mockk<LicenseTypeDao>()
    private val startTime = slot<Long>()
    private val endTime = slot<Long>()
    private var elapsed = 0L

    // Đề 30 câu, câu 1 là điểm liệt. Đáp án đúng: id * 10, đáp án sai: id * 10 + 1.
    private val questions = (1..30).map { id ->
        MockExamQuestionData(
            question = QuestionEntity(id, 2002, "Câu $id", null, isCritical = id == 1),
            answers = listOf(
                AnswerEntity(id * 10, id, "Đúng", true),
                AnswerEntity(id * 10 + 1, id, "Sai", false)
            ),
            images = emptyList()
        )
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockkStatic(SystemClock::class)
        every { SystemClock.elapsedRealtime() } answers { elapsed }

        coEvery { repository.getMockExamQuestions(1) } returns questions
        coEvery { repository.getMockExamByID(1) } returns MockExamEntity(mockExamID = 1, licenseTypeID = 1, examNumber = 7)
        coEvery { licenseTypeDao.getLicenseTypeByID(1) } returns
                LicenseTypeEntity(1, "B", 20, 30, 27, "")
        coEvery {
            repository.saveExamResult(
                any(), any(), capture(startTime), capture(endTime), any(), any(), any(), any()
            )
        } returns 1
    }

    @After
    fun tearDown() {
        unmockkStatic(SystemClock::class)
        Dispatchers.resetMain()
    }

    private fun TestScope.startExam(): MockExamTakingViewModel {
        val viewModel = MockExamTakingViewModel(repository, licenseTypeDao)
        viewModel.loadExam(1)
        advanceUntilIdle()
        return viewModel
    }

    private fun TestScope.isPassed(criticalAnswerID: Int?): Boolean {
        val viewModel = startExam()
        (2..30).forEach { viewModel.selectAnswer(it, it * 10) }
        criticalAnswerID?.let { viewModel.selectAnswer(1, it) }
        viewModel.submitExam()
        advanceUntilIdle()
        return viewModel.uiState.value.isPassed
    }

    @Test
    fun `submitExam should pass when critical question is correct`() =
        runTest(testDispatcher) { assertTrue(isPassed(criticalAnswerID = 10)) }

    @Test
    fun `submitExam should fail when critical question is wrong`() =
        runTest(testDispatcher) { assertFalse(isPassed(criticalAnswerID = 11)) }

    @Test
    fun `submitExam should fail when critical question is unanswered`() =
        runTest(testDispatcher) { assertFalse(isPassed(criticalAnswerID = null)) }

    @Test
    fun `submitExam should save the exam number`() =
        runTest(testDispatcher) {
            startExam().submitExam()
            advanceUntilIdle()

            coVerify {
                repository.saveExamResult(
                    any(), examNumber = 7, any(), any(), any(), any(), any(), any()
                )
            }
        }

    @Test
    fun `tickTimer should count time spent outside the app`() =
        runTest(testDispatcher) {
            val viewModel = startExam()

            elapsed += 5 * 60_000
            viewModel.tickTimer()

            assertEquals(15 * 60, viewModel.uiState.value.remainingTimeSeconds)
        }

    @Test
    fun `tickTimer should submit and cap duration when time ran out outside the app`() =
        runTest(testDispatcher) {
            val viewModel = startExam()

            elapsed += 60 * 60_000
            viewModel.tickTimer()
            advanceUntilIdle()

            assertTrue(viewModel.uiState.value.isSubmitted)
            assertEquals(0, viewModel.uiState.value.remainingTimeSeconds)
            assertEquals(20 * 60_000L, endTime.captured - startTime.captured)
        }
}
