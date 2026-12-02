import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.util.KeywordUtil
import internal.GlobalVariable
import qz.QzHelpers
if (!GlobalVariable.studentPassword) { KeywordUtil.markWarning('PB-04 BLOCKED: protected studentPassword belum diisi'); return }
def cookie = QzHelpers.loginCookie(GlobalVariable.studentEmail, GlobalVariable.studentPassword)
def start = WS.sendRequest(findTestObject('API/Quiz/StartAttempt', ['sessionCookie': cookie, 'slug': 'kategori-tidak-ada-practice']))
assert start.getStatusCode() in [404,409]
println("PASS PB-04: category without practice bank is rejected")
