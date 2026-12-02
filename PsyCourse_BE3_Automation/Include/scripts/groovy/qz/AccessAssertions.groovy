package qz

import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject

import com.kms.katalon.core.testobject.ConditionType
import com.kms.katalon.core.testobject.RequestObject
import com.kms.katalon.core.testobject.TestObject
import com.kms.katalon.core.testobject.TestObjectProperty
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webui.driver.DriverFactory
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import groovy.json.JsonSlurper
import internal.GlobalVariable
import org.openqa.selenium.By

class AccessAssertions {
	static final String PRIMARY = 'logika-test-2'
	static final String OTHER = 'numerik-test-2'
	private static final int TIMEOUT = 20
	private String cookie
	private boolean browserOpened = false

	private static TestObject element(String xpath) {
		TestObject object = new TestObject(xpath)
		object.addProperty('xpath', ConditionType.EQUALS, xpath)
		return object
	}

	private static String option() {
		return "//div[contains(@class,'test-option') and .//h3[starts-with(normalize-space(.),'Test 2')]]"
	}

	private Map request(String method, String path, int expected) {
		RequestObject request = new RequestObject("Access ${method}")
		request.setRestUrl(GlobalVariable.baseUrl + path)
		request.setRestRequestMethod(method)
		request.setHttpHeaderProperties([
			new TestObjectProperty('Cookie', ConditionType.EQUALS, cookie),
			new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/json')
		])
		def response = WS.sendRequest(request)
		def data = new JsonSlurper().parseText(response.getResponseText())
		assert data instanceof Map : "${method} ${path}: response bukan objek JSON"
		if (response.getStatusCode() == 409 && data.error?.code == 'NO_ACTIVE_QUESTIONS') {
			throw new IllegalStateException("BLOCKED: ${path} memerlukan soal aktif.")
		}
		WS.verifyResponseStatusCode(response, expected)
		return (Map) data
	}

	void open() {
		if (!GlobalVariable.studentEmail || !GlobalVariable.studentPassword) {
			throw new IllegalStateException('BLOCKED: isi studentEmail dan protected studentPassword di profil Staging.')
		}
		WebUI.openBrowser('')
		browserOpened = true
		WebUI.navigateToUrl(GlobalVariable.baseUrl + '/login')
		WebUI.waitForElementVisible(findTestObject('UI/Login/Email'), TIMEOUT)
		WebUI.setText(findTestObject('UI/Login/Email'), GlobalVariable.studentEmail)
		DriverFactory.getWebDriver().findElement(By.name('password')).sendKeys(GlobalVariable.studentPassword.toString())
		WebUI.click(findTestObject('UI/Login/Submit'))
		TestObject dashboard = element("//a[contains(@class,'course-tile') and @href='/courses/logika']")
		WebUI.waitForElementVisible(dashboard, TIMEOUT)
		WebUI.verifyElementVisible(dashboard)
		def session = DriverFactory.getWebDriver().manage().getCookieNamed('psycourse_session')
		assert session?.value : 'Cookie sesi tidak tersedia setelah login'
		cookie = 'psycourse_session=' + session.value
	}

	void close() {
		if (browserOpened) WebUI.closeBrowser()
	}

	Map testDetails() {
		Map test = (Map) request('GET', '/api/tests/' + PRIMARY, 200).test
		assert test.slug == PRIMARY && test.tipe == 'TEST_2'
		assert test.totalSoal instanceof Number && test.totalSoal > 0
		assert test.timerDetik instanceof Number && test.timerDetik > 0
		return test
	}

	List entitlements() {
		def access = request('GET', '/api/me', 200).akses
		assert access instanceof List : 'Response /api/me tidak memuat daftar akses'
		return (List) access
	}

	void requireAccount(String kind, Map test) {
		List access = entitlements()
		boolean premium = access.any { it.packageId == 'premium' }
		boolean single = access.any { it.packageId == 'single' && it.testId == test.id }
		boolean valid = kind == 'free' ? !premium && !access.any { it.packageId == 'single' } :
			kind == 'single' ? single && !premium : kind == 'premium' && premium
		if (!valid) {
			throw new IllegalStateException("BLOCKED: profil Staging harus menggunakan akun ${kind} yang sesuai untuk ${PRIMARY}.")
		}
	}

	void verifyAccess(String slug, boolean expected) {
		Map response = request('GET', "/api/tests/${slug}/access", 200)
		assert response.data instanceof Map && response.data.allowed instanceof Boolean
		assert response.data.allowed == expected : "Hak akses ${slug} tidak sesuai"
	}

	void verifyDeniedAttempt() {
		Map response = request('POST', "/api/tests/${PRIMARY}/attempts", 403)
		assert response.error?.code == 'TEST_ACCESS_DENIED'
	}

	void verifyCourse(String slug, boolean allowed) {
		String category = slug == PRIMARY ? 'logika' : 'numerik'
		WebUI.navigateToUrl(GlobalVariable.baseUrl + '/courses/' + category)
		TestObject heading = element(option() + "//h3[starts-with(normalize-space(.),'Test 2')]")
		WebUI.waitForElementVisible(heading, TIMEOUT)
		WebUI.verifyElementVisible(heading)
		if (allowed) {
			WebUI.verifyElementText(element(option() + "//span[contains(@class,'pill')]"), 'Aktif')
			WebUI.verifyElementVisible(element(option() + "//a[@href='/tests/${slug}' and contains(.,'Mulai tes')]"))
		} else {
			WebUI.verifyElementText(element(option() + "//span[contains(@class,'pill')]"), 'Premium')
			TestObject paywall = element(option() + "//button[contains(.,'Buka akses')]")
			WebUI.verifyElementVisible(paywall)
			WebUI.click(paywall)
			WebUI.verifyElementVisible(element("//div[@role='status']//strong[normalize-space(.)='Kamu masih menggunakan akun Free']"))
			WebUI.verifyElementVisible(element("//div[@role='status']//a[contains(@href,'/packages') and contains(.,'Lihat paket akses')]"))
		}
	}

	void startAndVerify() {
		WebUI.navigateToUrl(GlobalVariable.baseUrl + '/courses/logika')
		TestObject start = element(option() + "//a[@href='/tests/${PRIMARY}' and contains(.,'Mulai tes')]")
		WebUI.waitForElementClickable(start, TIMEOUT)
		WebUI.click(start)
		TestObject question = element("//div[contains(@class,'question-card')]/h2")
		WebUI.waitForElementVisible(question, TIMEOUT)
		WebUI.verifyElementVisible(question)
		WebUI.verifyElementVisible(element("//div[contains(@class,'timer')]"))
		String attemptId = WebUI.executeJavaScript("return window.sessionStorage.getItem(arguments[0]);", ['psycourse-attempt-' + PRIMARY]) as String
		assert attemptId : 'ID attempt UI tidak tersedia'
		Map actual = request('GET', '/api/attempts/' + attemptId, 200)
		assert actual.attempt.id == attemptId && actual.attempt.status == 'BERLANGSUNG'
		assert actual.test.slug == PRIMARY && actual.test.tipe == 'TEST_2'
		assert actual.attempt.deadlineAt
		assert actual.questions instanceof List && !actual.questions.isEmpty()
		assert actual.attempt.totalSoal == actual.questions.size()
		WebUI.verifyElementText(question, actual.questions[0].teks.toString())
	}
}
