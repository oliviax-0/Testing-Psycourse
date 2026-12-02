package qz

import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.kms.katalon.core.configuration.RunConfiguration
import com.kms.katalon.core.testobject.ConditionType
import com.kms.katalon.core.testobject.RequestObject
import com.kms.katalon.core.testobject.TestObject
import com.kms.katalon.core.testobject.TestObjectProperty
import com.kms.katalon.core.testobject.impl.HttpTextBodyContent
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webui.driver.DriverFactory
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import internal.GlobalVariable
import java.time.Instant
import org.openqa.selenium.By
import org.openqa.selenium.WebDriver

class QuizAssertions {
	private static final int TIMEOUT = 20
	private String cookie
	private String slug
	private String attemptId
	private Map initial
	private boolean browserOpened = false
	private WebDriver driver

	private static TestObject element(String xpath) {
		TestObject object = new TestObject(xpath)
		object.addProperty('xpath', ConditionType.EQUALS, xpath)
		return object
	}

	private static TestObject next() {
		return element("//div[contains(@class,'question-controls')]//button[contains(.,'Berikutnya')]")
	}

	private static TestObject previous() {
		return element("//div[contains(@class,'question-controls')]//button[contains(.,'Sebelumnya')]")
	}

	private static TestObject submit() {
		return element("//div[contains(@class,'question-controls')]//button[contains(.,'Kirim jawaban')]")
	}

	private static TestObject question() {
		return element("//div[contains(@class,'question-card')]/h2")
	}

	private static TestObject choice(int index) {
		return element("(//label[contains(@class,'answer-choice')]/input[@type='radio'])[${index + 1}]")
	}

	private Map request(String method, String path, Object body = null, int expected = 200, String session = null) {
		RequestObject request = new RequestObject('Quiz API ' + method)
		request.setRestUrl(GlobalVariable.baseUrl + path)
		request.setRestRequestMethod(method)
		request.setHttpHeaderProperties([
			new TestObjectProperty('Cookie', ConditionType.EQUALS, session ?: cookie),
			new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/json')
		])
		if (body != null) {
			request.setBodyContent(new HttpTextBodyContent(JsonOutput.toJson(body), 'application/json', 'UTF-8'))
		}
		def response = WS.sendRequest(request)
		WS.verifyResponseStatusCode(response, expected)
		def data = new JsonSlurper().parseText(response.getResponseText())
		assert data instanceof Map : "${method} ${path}: response bukan objek JSON"
		return (Map) data
	}

	private Map current() {
		return request('GET', '/api/attempts/' + attemptId)
	}

	private Map result() {
		return (Map) request('GET', '/api/results/' + attemptId).result
	}

	private void start(String testSlug) {
		assert GlobalVariable.studentEmail : 'BLOCKED: studentEmail belum diisi'
		assert GlobalVariable.studentPassword : 'BLOCKED: protected studentPassword belum diisi'
		slug = testSlug
		WebUI.openBrowser('')
		browserOpened = true
		driver = DriverFactory.getWebDriver()
		WebUI.navigateToUrl(GlobalVariable.baseUrl + '/login')
		WebUI.waitForElementVisible(findTestObject('UI/Login/Email'), TIMEOUT)
		WebUI.setText(findTestObject('UI/Login/Email'), GlobalVariable.studentEmail)
		DriverFactory.getWebDriver().findElement(By.name('password')).sendKeys(GlobalVariable.studentPassword.toString())
		WebUI.click(findTestObject('UI/Login/Submit'))
		TestObject category = element("//a[contains(@class,'course-tile') and @href='/courses/logika']")
		WebUI.waitForElementVisible(category, TIMEOUT)
		WebUI.verifyElementVisible(category)
		WebUI.click(category)
		TestObject startLink = element("//a[@href='/tests/${slug}' and contains(.,'Mulai tes')]")
		WebUI.waitForElementVisible(startLink, TIMEOUT)
		WebUI.verifyElementVisible(startLink)
		WebUI.click(startLink)
		WebUI.waitForElementVisible(question(), TIMEOUT)
		WebUI.verifyElementVisible(question())
		attemptId = WebUI.executeJavaScript("return window.sessionStorage.getItem(arguments[0]);", ['psycourse-attempt-' + slug]) as String
		assert attemptId : 'ID attempt UI tidak tersedia di sessionStorage'
		def browserCookie = DriverFactory.getWebDriver().manage().getCookieNamed('psycourse_session')
		assert browserCookie?.value : 'Cookie sesi browser tidak tersedia'
		cookie = 'psycourse_session=' + browserCookie.value
		initial = current()
		assert initial.attempt.id == attemptId
		assert initial.attempt.status == 'BERLANGSUNG'
		assert initial.test.slug == slug
		assert initial.questions instanceof List && !initial.questions.isEmpty()
		assert initial.attempt.totalSoal == initial.questions.size()
		assert initial.answers instanceof List && initial.answers.isEmpty()
		verifyQuestion(0)
	}

	private void verifyQuestion(int index) {
		Map expected = (Map) initial.questions[index]
		WebUI.verifyElementText(question(), expected.teks.toString())
		WebUI.verifyElementVisible(element("//div[contains(@class,'question-card')]//span[normalize-space(.)='Soal ${index + 1} dari ${initial.questions.size()}']"))
		assert expected.pilihan instanceof List && !expected.pilihan.isEmpty()
		expected.pilihan.eachWithIndex { value, i ->
			WebUI.verifyElementPresent(choice(i), TIMEOUT)
			WebUI.verifyElementText(element("(//label[contains(@class,'answer-choice')])[${i + 1}]/span[last()]"), value.toString())
		}
		assert DriverFactory.getWebDriver().findElements(By.cssSelector('label.answer-choice input[type=radio]')).size() == expected.pilihan.size()
	}

	private void select(int questionIndex, int choiceIndex) {
		WebUI.waitForElementClickable(choice(choiceIndex), TIMEOUT)
		WebUI.click(choice(choiceIndex))
		WebUI.verifyElementChecked(choice(choiceIndex), TIMEOUT)
		long until = System.currentTimeMillis() + TIMEOUT * 1000L
		Map actual
		while (true) {
			actual = current()
			if (actual.answers.any { it.questionId == initial.questions[questionIndex].id && it.pilihan == choiceIndex }) break
			assert System.currentTimeMillis() < until : "Jawaban soal ${questionIndex + 1} tidak tersimpan"
			Thread.sleep(250)
		}
		assert actual.attempt.status == 'BERLANGSUNG'
	}

	private void goNext(int index) {
		WebUI.waitForElementClickable(next(), TIMEOUT)
		WebUI.click(next())
		verifyQuestion(index)
	}

	private void goToLast(boolean answerAll) {
		for (int i = 0; i < initial.questions.size(); i++) {
			if (answerAll) select(i, 0)
			if (i + 1 < initial.questions.size()) goNext(i + 1)
		}
		WebUI.verifyElementVisible(submit())
	}

	private Map submitUi() {
		WebUI.waitForElementClickable(submit(), TIMEOUT)
		WebUI.click(submit())
		TestObject score = element("//div[contains(@class,'result-score')]//strong")
		WebUI.waitForElementVisible(score, TIMEOUT)
		Map actual = result()
		assert actual.attemptId == attemptId && actual.status == 'SELESAI'
		assert actual.totalSoal == initial.questions.size()
		assert actual.skor >= 0 && actual.skor <= actual.totalSoal
		assert actual.persentase == Math.round(actual.skor * 100.0d / actual.totalSoal)
		assert actual.selesaiPada != null && !actual.expired
		WebUI.verifyElementText(score, "${actual.skor}/${actual.totalSoal}")
		WebUI.verifyElementText(element("//section[contains(@class,'panel-card')]//h1"), 'Bagus sudah menyelesaikan tes!')
		WebUI.verifyElementVisible(element("//section[contains(@class,'panel-card')]//p[contains(.,'Persentase: ${actual.persentase}%')]"))
		Map after = current()
		assert after.attempt.status == actual.status && after.attempt.skor == actual.skor
		return actual
	}

	private void timer() {
		assert initial.test.tipe == 'TEST_2'
		assert initial.test.timerDetik instanceof Number && initial.test.timerDetik > 0
		assert initial.attempt.deadlineAt
		long startTime = Instant.parse(initial.attempt.mulaiPada.toString()).toEpochMilli()
		long deadline = Instant.parse(initial.attempt.deadlineAt.toString()).toEpochMilli()
		assert deadline - startTime == initial.test.timerDetik.longValue() * 1000L : 'Deadline tidak sesuai timer server'
		TestObject clock = element("//div[contains(@class,'timer')]")
		WebUI.verifyElementVisible(clock)
		WebUI.verifyMatch(WebUI.getText(clock), '^\\d{2,}:\\d{2}$', true)
	}

	private void expire(boolean manipulateDisplay) {
		timer()
		select(0, 0)
		Map before = current()
		if (manipulateDisplay) {
			WebUI.executeJavaScript("document.querySelector('.timer').textContent = '99:59';", [])
			assert current().attempt.deadlineAt == before.attempt.deadlineAt : 'Deadline server berubah setelah manipulasi UI'
		}
		TestObject score = element("//div[contains(@class,'result-score')]//strong")
		assert WebUI.waitForElementVisible(score, initial.test.timerDetik.intValue() + TIMEOUT) :
			'Halaman hasil tidak muncul otomatis setelah waktu tes habis'
		Map after = current()
		Map actual = result()
		assert after.attempt.status == 'KEDALUWARSA'
		assert after.attempt.deadlineAt == before.attempt.deadlineAt
		assert after.answers == before.answers : 'Jawaban yang tersimpan berubah setelah waktu habis'
		assert actual.status == 'KEDALUWARSA' && actual.expired
		assert actual.skor >= 0 && actual.skor <= before.answers.size()
		WebUI.verifyElementText(score, "${actual.skor}/${actual.totalSoal}")
		Map denied = request('PUT', '/api/attempts/' + attemptId + '/answers', [questionId: initial.questions[0].id, pilihan: 0], 409)
		assert denied.error.code == 'ATTEMPT_EXPIRED'
	}

	private static int correctChoice(Map keys, Map questionData) {
		assert keys.containsKey(questionData.id) : "Fixture kunci tidak memiliki ID soal ${questionData.id}"
		def key = keys[questionData.id]
		assert key instanceof Integer && key >= 0 && key < questionData.pilihan.size() : 'Indeks kunci fixture tidak valid'
		return key
	}

	private void scoreFixture(Map keys) {
		assert initial.questions.size() >= 2 : 'Fixture skor memerlukan setidaknya dua soal'
		int expectedScore = 0
		for (int i = 0; i < initial.questions.size(); i++) {
			Map questionData = (Map) initial.questions[i]
			int key = correctChoice(keys, questionData)
			assert questionData.pilihan.size() >= 2 : 'Fixture memerlukan minimal dua pilihan per soal'
			int selection = i % 2 == 0 ? key : (key + 1) % questionData.pilihan.size()
			select(i, selection)
			if (selection == key) expectedScore++
			if (i + 1 < initial.questions.size()) goNext(i + 1)
		}
		Map persisted = current()
		assert persisted.answers.size() == initial.questions.size()
		Map actual = submitUi()
		assert actual.skor == expectedScore : 'Skor berbeda dari fixture kunci tepercaya'
		assert actual.persentase == Math.round(expectedScore * 100.0d / initial.questions.size())
	}

	private boolean hasUnansweredWarning() {
		String text = "translate(normalize-space(.), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz')"
		String warning = "//*[self::p or self::span or self::div[not(*)] or @role='alert' or @role='status' or @role='dialog']" +
			"[contains(${text}, 'belum dijawab') or contains(${text}, 'belum terjawab') or contains(${text}, 'jawaban kosong') or contains(${text}, 'soal kosong') or contains(${text}, 'tidak dijawab')]"
		return DriverFactory.getWebDriver().findElements(By.xpath(warning)).any { it.isDisplayed() }
	}

	private void partiallyAnswered(Map keys) {
		assert initial.questions.size() >= 2 : 'QZ-11 memerlukan setidaknya dua soal'
		int answer = correctChoice(keys, (Map) initial.questions[0])
		select(0, answer)
		goToLast(false)
		Map before = current()
		assert before.answers.size() == 1
		assert before.answers[0].questionId == initial.questions[0].id && before.answers[0].pilihan == answer
		boolean warned = hasUnansweredWarning()
		Map actual = submitUi()
		assert actual.skor == 1 : 'Skor harus hanya menghitung satu jawaban benar; soal kosong tidak mendapat nilai'
		assert actual.persentase == Math.round(100.0d / initial.questions.size())
		assert current().answers == before.answers : 'Jawaban berubah setelah tes dikirim'
		assert warned || hasUnansweredWarning() : 'Tidak ada peringatan eksplisit bahwa ada soal yang belum dijawab'
	}

	private static void blocked(String reason) {
		throw new IllegalStateException('BLOCKED: ' + reason)
	}

	private static void concurrentAttempts() {
		QuizAssertions first = new QuizAssertions()
		QuizAssertions second = new QuizAssertions()
		try {
			first.start('logika-test-2')
			first.timer()
			// Katalon closes the active driver when opening another browser.
			DriverFactory.changeWebDriver(null)
			RunConfiguration.removeDriver(null)
			second.start('logika-test-2')
			second.timer()
			assert first.attemptId != second.attemptId : 'Dua browser menghasilkan attempt yang sama'
			assert first.cookie != second.cookie : 'Dua browser tidak memiliki sesi terpisah'
			assert first.initial.questions[0].id == second.initial.questions[0].id
			assert first.initial.questions[0].pilihan.size() >= 2
			DriverFactory.changeWebDriver(first.driver)
			first.select(0, 0)
			DriverFactory.changeWebDriver(second.driver)
			second.select(0, 1)
			Map a = first.current()
			Map b = second.current()
			assert a.answers.size() == 1 && a.answers[0].pilihan == 0
			assert b.answers.size() == 1 && b.answers[0].pilihan == 1
			WebUI.verifyElementChecked(choice(1), TIMEOUT)
			DriverFactory.changeWebDriver(first.driver)
			WebUI.verifyElementChecked(choice(0), TIMEOUT)
		} finally {
			try {
				if (second.browserOpened) {
					if (second.driver != null) DriverFactory.changeWebDriver(second.driver)
					WebUI.closeBrowser()
				}
			} finally {
				if (first.browserOpened) {
					if (first.driver != null) DriverFactory.changeWebDriver(first.driver)
					WebUI.closeBrowser()
				}
			}
		}
	}

	static void run(String id) {
		Map scoreKeys = null
		if (id in ['QZ-08', 'QZ-11']) {
			String fixturePath = System.getenv('PSYCOURSE_QZ_ANSWER_KEY_FILE')
			if (!fixturePath) blocked("${id} memerlukan PSYCOURSE_QZ_ANSWER_KEY_FILE dari fixture tepercaya, bukan API publik.")
			File fixture = new File(fixturePath)
			assert fixture.isFile() : 'File fixture kunci jawaban tidak ditemukan'
			def parsed = new JsonSlurper().parse(fixture, 'UTF-8')
			assert parsed instanceof Map : 'Fixture kunci harus berupa objek JSON ID soal ke indeks jawaban'
			scoreKeys = (Map) parsed
		}
		if (id == 'QZ-09') {
			concurrentAttempts()
			return
		}
		if (id == 'QZ-13') blocked('QZ-13: aplikasi menyimpan ID attempt di sessionStorage; pemulihan setelah browser ditutup belum didukung.')
		if (id == 'QZ-14' && (!GlobalVariable.adminEmail || !GlobalVariable.adminPassword)) blocked('QZ-14 memerlukan akun kedua yang berbeda.')
		if (id == 'QZ-14' && GlobalVariable.adminEmail.toString().equalsIgnoreCase(GlobalVariable.studentEmail.toString())) blocked('QZ-14 memerlukan akun kedua yang berbeda.')
		QuizAssertions test = new QuizAssertions()
		try {
			test.start(id in ['QZ-05', 'QZ-06', 'QZ-07'] ? 'logika-test-2' : 'logika-test-1')
			switch (id) {
				case 'QZ-01':
					assert test.initial.test.tipe == 'TEST_1'
					assert test.initial.questions.size() == 5 : 'QZ-01 memerlukan lima soal aktif'
					assert test.initial.attempt.deadlineAt == null
					WebUI.verifyElementVisible(next())
					WebUI.verifyElementNotPresent(element("//div[contains(@class,'timer')]"), 1)
					break
				case 'QZ-02':
					assert test.initial.questions.size() >= 2
					test.select(0, 0)
					test.goNext(1)
					test.select(1, 0)
					WebUI.waitForElementClickable(previous(), TIMEOUT)
					WebUI.click(previous())
					test.verifyQuestion(0)
					WebUI.verifyElementChecked(choice(0), TIMEOUT)
					Map answers = test.current()
					assert answers.answers.size() == 2
					assert answers.answers.any { it.questionId == test.initial.questions[0].id && it.pilihan == 0 }
					assert answers.answers.any { it.questionId == test.initial.questions[1].id && it.pilihan == 0 }
					break
				case 'QZ-03':
					assert test.initial.test.timerDetik == null && test.initial.attempt.deadlineAt == null
					WebUI.verifyElementNotPresent(element("//div[contains(@class,'timer')]"), 1)
					WebUI.delay(180)
					Map later = test.current()
					assert later.attempt.status == 'BERLANGSUNG' && later.attempt.deadlineAt == null
					test.verifyQuestion(0)
					break
				case 'QZ-04':
					test.goToLast(true)
					assert test.current().answers.size() == test.initial.questions.size()
					test.submitUi()
					break
				case 'QZ-05':
					test.timer()
					assert test.current().attempt.deadlineAt == test.initial.attempt.deadlineAt
					break
				case 'QZ-06':
				case 'QZ-07':
					test.expire(id == 'QZ-07')
					break
				case 'QZ-08':
					test.scoreFixture(scoreKeys)
					break
				case 'QZ-10':
					test.goToLast(false)
					assert test.current().answers.isEmpty()
					Map emptyResult = test.submitUi()
					assert emptyResult.skor == 0 && emptyResult.persentase == 0
					break
				case 'QZ-11':
					test.partiallyAnswered(scoreKeys)
					break
				case 'QZ-12':
					test.goToLast(false)
					Map first = test.submitUi()
					Map again = (Map) test.request('POST', '/api/attempts/' + test.attemptId + '/submit').result
					assert again == first : 'Submit ulang mengubah hasil'
					break
				case 'QZ-14':
					String other = QzHelpers.loginCookie(GlobalVariable.adminEmail, GlobalVariable.adminPassword)
					assert other != test.cookie : 'Sesi kedua harus berbeda'
					Map denied = test.request('GET', '/api/attempts/' + test.attemptId, null, 404, other)
					assert denied.error.code == 'ATTEMPT_NOT_FOUND'
					assert test.current().attempt.status == 'BERLANGSUNG'
					test.verifyQuestion(0)
					break
				case 'QZ-15':
					assert test.current().answers.isEmpty()
					Map manipulated = (Map) test.request('POST', '/api/attempts/' + test.attemptId + '/submit', [skor: 999, score: 999, totalSoal: 999]).result
					assert manipulated.skor == 0 && manipulated.totalSoal == test.initial.questions.size()
					WebUI.navigateToUrl(GlobalVariable.baseUrl + '/results/' + test.attemptId)
					TestObject score = element("//div[contains(@class,'result-score')]//strong")
					WebUI.waitForElementVisible(score, TIMEOUT)
					WebUI.verifyElementText(score, "0/${manipulated.totalSoal}")
					assert test.result() == manipulated
					break
				case 'QZ-16':
					assert test.initial.questions[0].pilihan.size() >= 2 : 'QZ-16 memerlukan setidaknya dua pilihan jawaban'
					test.select(0, 0)
					Map saved = test.current()
					assert saved.answers.size() == 1 && saved.answers[0].questionId == test.initial.questions[0].id && saved.answers[0].pilihan == 0
					test.goToLast(false)
					test.submitUi()
					Map before = test.current()
					assert before.answers == saved.answers : 'Jawaban berubah setelah submit'
					WebUI.executeJavaScript("window.sessionStorage.setItem(arguments[0], arguments[1]);", ['psycourse-attempt-' + test.slug, test.attemptId])
					WebUI.navigateToUrl(GlobalVariable.baseUrl + '/tests/' + test.slug)
					TestObject resultScore = element("//div[contains(@class,'result-score')]//strong")
					assert WebUI.waitForElementVisible(resultScore, TIMEOUT) : 'Attempt selesai tidak mengarah ke halaman hasil'
					assert new URI(DriverFactory.getWebDriver().getCurrentUrl()).path == '/results/' + test.attemptId : 'Halaman hasil bukan untuk attempt yang sama'
					WebUI.verifyElementNotPresent(question(), 1)
					Map denied = test.request('PUT', '/api/attempts/' + test.attemptId + '/answers', [questionId: test.initial.questions[0].id, pilihan: 1], 409)
					assert denied.error.code == 'ATTEMPT_FINISHED'
					Map after = test.current()
					assert after.attempt.status == 'SELESAI' && after.answers == before.answers : 'Status atau jawaban berubah setelah PUT ditolak'
					WebUI.verifyElementVisible(resultScore)
					break
				default:
					throw new IllegalArgumentException('Test case tidak dikenal: ' + id)
			}
		} finally {
			if (test.browserOpened) WebUI.closeBrowser()
		}
	}
}
