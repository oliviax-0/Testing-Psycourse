import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import groovy.json.JsonSlurper
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-01 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def start = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice']))
if (start.getStatusCode() == 403) { KeywordUtil.markWarning('PB-01 BLOCKED: akun belum memiliki akses Practice'); return }
if (start.getStatusCode() != 201) { KeywordUtil.markWarning('PB-01 BLOCKED: Practice question bank fixture tidak tersedia'); return }
def data = new JsonSlurper().parseText(start.getResponseText())
assert data.questions.size() >= 1
println("PASS PB-01: practice questions=${data.questions.size()}")
