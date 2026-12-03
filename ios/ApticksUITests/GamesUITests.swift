import XCTest

// Plays the mind games on the fake backend and keeps screenshots: a few
// Dart Range throws with their landing, and a Seat Them run.
final class GamesUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = false
        app = XCUIApplication()
    }

    private func launch(_ game: String, extra: [String] = []) {
        app.launchArguments = ["-FakeBackend", "-apticks-onboarding-done", "YES", "-apticks-tour-done", "YES", "-OpenGame", game] + extra
        app.launch()
        sleep(4)
    }

    private func snap(_ name: String) {
        let shot = XCTAttachment(screenshot: app.screenshot())
        shot.name = name
        shot.lifetime = .keepAlways
        add(shot)
    }

    @MainActor
    func testDartRange() {
        launch("dartRange")
        let throwButton = app.buttons["THROW 🎯"]
        XCTAssertTrue(throwButton.waitForExistence(timeout: 10))
        snap("d01-aim")
        let start = app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.62))
        start.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.33, dy: 0.62)))
        throwButton.tap()
        sleep(1)
        snap("d04-landed")
    }

    // A run from the first table: drag, tap-to-seat, the one hint, then solve with what's left.
    @MainActor
    func testSeatThem() {
        launch("seatThem")
        let go = app.buttons["START ▶"]
        XCTAssertTrue(go.waitForExistence(timeout: 20))
        snap("s00-intro")
        go.tap()
        sleep(1)
        snap("s01-table4")
        app.buttons["Aarav"].press(forDuration: 0.1, thenDragTo: app.buttons["Seat 1"])
        sleep(1)
        snap("s02-dragged")
        app.buttons["Bela"].tap()
        snap("s03-selected")
        app.buttons["Seat 3"].tap()
        sleep(1)
        app.buttons["Hint"].tap()
        sleep(1)
        snap("s04-hint-used")
        XCTAssertTrue(app.buttons["No hints"].exists)
    }

    // The biggest table: 10 friends, hard clues.
    @MainActor
    func testSeatThemBigTable() {
        launch("seatThem", extra: ["-SeatStartRound", "6"])
        let go = app.buttons["START ▶"]
        XCTAssertTrue(go.waitForExistence(timeout: 30))
        go.tap()
        sleep(1)
        snap("s10-table10")
        app.buttons["Chirag"].tap()
        app.buttons["Seat 4"].tap()
        app.buttons["Diya"].tap()
        snap("s11-table10-holding")
    }

    // Code Runner: Tiko runs the code, pick a gem, see the answer.
    @MainActor
    func testCodeRunner() {
        launch("codeRunner")
        let gem = app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Answer'")).firstMatch
        XCTAssertTrue(gem.waitForExistence(timeout: 15))
        sleep(3)
        snap("c01-ask")
        gem.tap()
        sleep(1)
        snap("c02-answered")
        XCTAssertTrue(app.buttons["NEXT →"].exists)
    }

    // A surprise gate round: drag a gate into a box.
    @MainActor
    func testCodeRunnerGate() {
        launch("codeRunner", extra: ["-CodeGateFirst"])
        let gate = app.buttons.matching(NSPredicate(format: "label ENDSWITH ' gate'")).firstMatch
        XCTAssertTrue(gate.waitForExistence(timeout: 15))
        sleep(1)
        snap("c10-gates")
        let box = app.descendants(matching: .any)["Gate box"].firstMatch
        if box.exists { gate.press(forDuration: 0.1, thenDragTo: box) }
        sleep(1)
        snap("c11-gate-placed")
    }

    // Word Slice: swipe across a tile, then tap one.
    @MainActor
    func testWordSlice() {
        launch("wordSlice")
        sleep(2)
        snap("w01-start")
        // A swipe across the first row of tiles.
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.08, dy: 0.33))
        from.press(forDuration: 0.05, thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.92, dy: 0.35)))
        snap("w02-swiped")
        sleep(1)
        snap("w03-after")
    }

    // Crack the Lock: roll a dial, a wrong try (clue marks show), the hint.
    @MainActor
    func testCrackLock() {
        launch("crackLock")
        let go = app.buttons["START ▶"]
        XCTAssertTrue(go.waitForExistence(timeout: 20))
        go.tap()
        sleep(1)
        snap("k01-lock")
        app.buttons["UNLOCK 🔑"].tap()
        sleep(1)
        snap("k02-wrong")
        app.buttons["Hint"].tap()
        sleep(1)
        snap("k03-hint")
    }

    @MainActor
    func testCrackLockBig() {
        launch("crackLock", extra: ["-LockStartLevel", "5"])
        let go = app.buttons["START ▶"]
        XCTAssertTrue(go.waitForExistence(timeout: 20))
        go.tap()
        sleep(1)
        snap("k10-four-digits")
    }

    // Each game is one clock now: shorten it and reach the end screen.
    @MainActor
    func testCodeRunnerTimesUp() {
        launch("codeRunner", extra: ["-RunSeconds", "4"])
        XCTAssertTrue(app.buttons.matching(NSPredicate(format: "label BEGINSWITH 'Answer'")).firstMatch.waitForExistence(timeout: 15))
        snap("c20-clock")
        XCTAssertTrue(app.buttons["Play again"].waitForExistence(timeout: 15))
        sleep(1)
        snap("c21-times-up")
    }

    @MainActor
    func testWordSliceTimesUp() {
        launch("wordSlice", extra: ["-RunSeconds", "9"])
        XCTAssertTrue(app.buttons["Skip →"].waitForExistence(timeout: 10))
        snap("w20-clock")
        XCTAssertTrue(app.buttons["Play again"].waitForExistence(timeout: 15))
        sleep(1)
        snap("w21-times-up")
    }

    @MainActor
    func testDartRangeTimesUp() {
        launch("dartRange", extra: ["-RunSeconds", "9"])
        XCTAssertTrue(app.buttons["THROW 🎯"].waitForExistence(timeout: 10))
        snap("d20-clock")
        XCTAssertTrue(app.buttons["Play again"].waitForExistence(timeout: 15))
        sleep(1)
        snap("d21-times-up")
    }
}
