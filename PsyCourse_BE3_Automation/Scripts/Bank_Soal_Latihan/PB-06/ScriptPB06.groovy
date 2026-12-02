import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.testobject.RequestObject
import com.kms.katalon.core.testobject.TestObject
import com.kms.katalon.core.testobject.TestObjectProperty
import com.kms.katalon.core.testobject.ConditionType
import com.kms.katalon.core.testobject.impl.HttpTextBodyContent
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webui.driver.DriverFactory
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import groovy.json.JsonSlurper
import internal.GlobalVariable
import org.openqa.selenium.By
import qz.QzHelpers
if (!GlobalVariable.studentEmail || !GlobalVariable.studentPassword) {
	throw new IllegalStateException('PB-06 BLOCKED: isi studentEmail dan protected studentPassword di profil Staging')
}
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def startRequest = findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice'])
startRequest.setRestUrl(GlobalVariable.baseUrl + '/api/tests/logika-practice/attempts')
def start = WS.sendRequest(startRequest)
WS.verifyResponseStatusCode(start, 201)
def data = new JsonSlurper().parseText(start.getResponseText())
assert data.attempt.id && data.questions instanceof List && !data.questions.isEmpty() : 'PB-06 memerlukan attempt latihan dengan soal'
def request = new RequestObject('PB06_EmptyPracticeAnswer')
request.setRestUrl(GlobalVariable.baseUrl + '/api/attempts/' + data.attempt.id + '/answers')
request.setRestRequestMethod('PUT')
request.setHttpHeaderProperties([
	new TestObjectProperty('Cookie', ConditionType.EQUALS, cookie),
	new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/json')
])
request.setBodyContent(new HttpTextBodyContent('{"questionId":"' + data.questions[0].id + '"}', 'application/json', 'UTF-8'))
def response = WS.sendRequest(request)
WS.verifyResponseStatusCode(response, 400)
def getAttempt = {
	def get = findTestObject('API/Quiz/GetAttempt', ['sessionCookie': cookie, 'attemptId': data.attempt.id])
	get.setRestUrl(GlobalVariable.baseUrl + '/api/attempts/' + data.attempt.id)
	def result = WS.sendRequest(get)
	WS.verifyResponseStatusCode(result, 200)
	new JsonSlurper().parseText(result.getResponseText())
}
assert getAttempt().answers.isEmpty() : 'Jawaban kosong tersimpan setelah request ditolak'

def element = { String xpath ->
	def object = new TestObject(xpath)
	object.addProperty('xpath', ConditionType.EQUALS, xpath)
	object
}
boolean browserOpened = false
try {
	WebUI.openBrowser('')
	browserOpened = true
	WebUI.navigateToUrl(GlobalVariable.baseUrl + '/login')
	WebUI.waitForElementVisible(findTestObject('UI/Login/Email'), 20)
	WebUI.setText(findTestObject('UI/Login/Email'), GlobalVariable.studentEmail)
	DriverFactory.getWebDriver().findElement(By.name('password')).sendKeys(GlobalVariable.studentPassword.toString())
	WebUI.click(findTestObject('UI/Login/Submit'))
	WebUI.waitForElementVisible(element("//a[contains(@class,'course-tile') and @href='/courses/logika']"), 20)
	WebUI.executeJavaScript("window.sessionStorage.setItem(arguments[0], arguments[1]);", ['psycourse-attempt-logika-practice', data.attempt.id])
	WebUI.navigateToUrl(GlobalVariable.baseUrl + '/tests/logika-practice')
	WebUI.waitForElementVisible(element("//div[contains(@class,'question-card')]/h2"), 20)
	assert WebUI.executeJavaScript("return window.sessionStorage.getItem(arguments[0]);", ['psycourse-attempt-logika-practice']) == data.attempt.id : 'UI tidak menggunakan attempt yang diuji'
	WebUI.verifyElementText(element("//div[contains(@class,'question-card')]/h2"), data.questions[0].teks.toString())

	def driver = DriverFactory.getWebDriver()
	def guidance = {
		List texts = driver.executeScript('''
			return Array.from(document.querySelectorAll('p, span, div, [role="alert"], [role="status"], [role="dialog"]'))
				.filter(element => {
					const role = element.getAttribute('role');
					return (element.tagName !== 'DIV' || !element.children.length || ['alert', 'status', 'dialog'].includes(role)) &&
						!element.closest('label.answer-choice') && element.getClientRects().length > 0 &&
						getComputedStyle(element).visibility === 'visible';
				})
				.map(element => element.innerText);
		''')
		texts.any {
			String text = it.toLowerCase(Locale.ROOT).replaceAll('\\s+', ' ')
			(text =~ /\b(pilih|pilihlah|memilih)\b.{0,60}\bjawaban\b/).find() ||
				(text =~ /\bjawaban\b.{0,60}\b(harus|wajib)\b.{0,30}\bdipilih\b/).find()
		}
	}
	assert !guidance() : 'Pesan memilih jawaban sudah terlihat sebelum tindakan tanpa jawaban'
	boolean warned = false
	for (int i = 0; i < data.questions.size() && !warned; i++) {
		String label = i + 1 == data.questions.size() ? 'Selesai latihan' : 'Berikutnya'
		def button = element("//div[contains(@class,'question-controls')]//button[contains(.,'${label}')]")
		WebUI.waitForElementClickable(button, 20)
		WebUI.click(button)
		long until = System.currentTimeMillis() + 20000L
		while (System.currentTimeMillis() < until) {
			if (guidance()) {
				warned = true
				break
			}
			if (i + 1 < data.questions.size() && !driver.findElements(By.xpath("//div[contains(@class,'question-card')]//span[normalize-space(.)='Soal ${i + 2} dari ${data.questions.size()}']")).isEmpty()) break
			if (driver.getCurrentUrl().contains('/results/')) break
			Thread.sleep(250)
		}
		if (!warned && i + 1 < data.questions.size()) {
			assert !driver.findElements(By.xpath("//div[contains(@class,'question-card')]//span[normalize-space(.)='Soal ${i + 2} dari ${data.questions.size()}']")).isEmpty() : 'Tidak ada pesan memilih jawaban dan soal berikutnya tidak terbuka'
		}
	}
	assert warned : 'UI tidak menampilkan pesan untuk memilih jawaban terlebih dahulu'
	assert getAttempt().answers.isEmpty() : 'Jawaban kosong tersimpan setelah interaksi UI'
	println('PASS PB-06: API menolak jawaban kosong dan UI menampilkan pesan memilih jawaban')
} finally {
	if (browserOpened) WebUI.closeBrowser()
}
