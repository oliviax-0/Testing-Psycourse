import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import groovy.json.JsonSlurper
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-08 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def logika = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'logika-practice']))
def numerik = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'numerik-practice']))
if (logika.getStatusCode() != 201 || numerik.getStatusCode() != 201) { KeywordUtil.markWarning('PB-08 BLOCKED: Practice fixtures tidak tersedia'); return }
def a = new JsonSlurper().parseText(logika.getResponseText())
def b = new JsonSlurper().parseText(numerik.getResponseText())
def cross = findTestObject('API/Quiz/SaveAnswer', ['sessionCookie': cookie, 'attemptId': a.attempt.id, 'questionId': b.questions[0].id, 'pilihan': 0])
def response = WS.sendRequest(cross)
assert response.getStatusCode() == 400
println("PASS PB-08: cross-category question rejected")
