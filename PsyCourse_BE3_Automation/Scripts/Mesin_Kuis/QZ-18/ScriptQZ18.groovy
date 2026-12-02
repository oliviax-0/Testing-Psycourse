import qz.AccessAssertions

def test = new AccessAssertions()
try {
	test.open()
	def details = test.testDetails()
	test.requireAccount('single', details)
	test.verifyAccess(AccessAssertions.PRIMARY, true)
	test.verifyAccess(AccessAssertions.OTHER, false)
	test.verifyCourse(AccessAssertions.PRIMARY, true)
	test.verifyCourse(AccessAssertions.OTHER, false)
	test.startAndVerify()
} finally {
	test.close()
}
