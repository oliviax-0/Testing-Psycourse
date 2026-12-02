import qz.AccessAssertions

def test = new AccessAssertions()
try {
	test.open()
	def details = test.testDetails()
	test.requireAccount('premium', details)
	test.verifyAccess(AccessAssertions.PRIMARY, true)
	test.verifyAccess(AccessAssertions.OTHER, true)
	test.verifyCourse(AccessAssertions.PRIMARY, true)
	test.verifyCourse(AccessAssertions.OTHER, true)
	test.startAndVerify()
} finally {
	test.close()
}
