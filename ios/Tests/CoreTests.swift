import XCTest
@testable import SansReelsCore

final class LockTests: XCTestCase {
    let derive: Lock.Derive = { code, salt in Data(code.utf8.reversed()) + salt }
    let salt = Data([1, 2, 3])

    func locked() -> Lock {
        var lock = Lock()
        XCTAssertTrue(lock.set("482915", salt: salt, derive: derive))
        return lock
    }

    func testCodeRules() {
        for bad in ["", "12345", "12345a", "١٢٣٤٥٦"] { XCTAssertFalse(Lock.isValid(bad), bad) }
        XCTAssertTrue(Lock.isValid("123456"))
        var lock = locked()
        XCTAssertFalse(lock.set("000000", salt: salt, derive: derive), "un code existant ne se remplace pas")
        XCTAssertEqual(lock.check("482915", now: 0, derive: derive), .right)
    }

    func testCodeIsNeverStoredInClear() throws {
        var lock = Lock()
        _ = lock.set("482915", salt: salt, derive: { _, _ in Data([9]) })
        XCTAssertFalse(String(decoding: try JSONEncoder().encode(lock), as: UTF8.self).contains("482915"))
    }

    func testWrongCodesWaitLongerAndLonger() {
        var lock = locked()
        for left in [4, 3, 2, 1] { XCTAssertEqual(lock.check("000000", now: 0, derive: derive), .wrong(triesLeft: left)) }
        XCTAssertEqual(lock.check("000000", now: 0, derive: derive), .wait(seconds: 300))
        XCTAssertEqual(lock.check("482915", now: 299, derive: derive), .wait(seconds: 1), "même le bon code attend")
        XCTAssertEqual(lock.check("000000", now: 300, derive: derive), .wait(seconds: 600))
        XCTAssertEqual(lock.check("482915", now: 900, derive: derive), .right)
        XCTAssertEqual(lock.check("000000", now: 900, derive: derive), .wrong(triesLeft: 4))
    }

    func testWaitNeverExceedsADay() {
        var lock = locked(), now = 0
        for _ in 0..<80 { if case .wait(let seconds) = lock.check("0", now: now, derive: derive) { XCTAssertLessThanOrEqual(seconds, Lock.day); now += seconds } }
        XCTAssertEqual(lock.check("0", now: now, derive: derive), .wait(seconds: Lock.day))
    }

    func testRestartRestartsWaitsAndEndsPause() {
        var lock = locked()
        lock.askEmergency(now: 50_000)
        lock.startPause(seconds: 900, now: 50_000)
        lock.refresh(now: 20)
        XCTAssertEqual(lock.emergency, Wait(start: 20, length: Lock.day))
        XCTAssertEqual(lock.pauseLeft(now: 20), 0)
        XCTAssertFalse(lock.emergencyIsOver(now: 20 + Lock.day - 1))
        XCTAssertTrue(lock.emergencyIsOver(now: 20 + Lock.day))
    }

    func testAskingAgainDoesNotRestartEmergency() {
        var lock = locked()
        lock.askEmergency(now: 0)
        lock.askEmergency(now: 5000)
        XCTAssertTrue(lock.emergencyIsOver(now: Lock.day))
    }

    func testNoEmergencyWithoutCode() {
        var lock = Lock()
        lock.askEmergency(now: 0)
        XCTAssertFalse(lock.emergencyIsOver(now: Lock.day * 2))
    }
}

final class AppStateTests: XCTestCase {
    func testReelsRunOutAndComeBackTomorrow() {
        var state = AppState()
        XCTAssertEqual(state.rules(now: 0, day: 10)["reels"], true)
        state.spend(15 * 60, on: .instagram, watching: true, now: 0, day: 10)
        XCTAssertEqual(state.rules(now: 0, day: 10)["reels"], false)
        XCTAssertEqual(state.rules(now: 0, day: 9)["reels"], false, "reculer la date ne rend rien")
        XCTAssertEqual(state.rules(now: 0, day: 11)["reels"], true)
    }

    func testOnlyReelsAreCounted() {
        var state = AppState()
        state.spend(3600, on: .instagram, watching: false, now: 0, day: 1)
        XCTAssertEqual(state.reels.left(day: 1), 900)
        XCTAssertEqual(state.stats.seconds(.instagram, day: 1), 3600)
    }

    func testChoosingRepairsAFutureDay() {
        var reels = DailyReels()
        reels.watch(900, day: 500)
        reels.choose(minutes: 5, day: 10)
        XCTAssertEqual(reels.left(day: 10), 0)
        XCTAssertEqual(reels.left(day: 11), 300)
    }

    func testZeroMinutes() {
        var state = AppState()
        state.reels.choose(minutes: 0, day: 1)
        XCTAssertEqual(state.rules(now: 0, day: 2)["reels"], false)
    }

    func testPauseOpensEverythingWithoutCounting() {
        var state = AppState()
        state.reels.choose(minutes: 0, day: 1)
        state.sleep.isOn = true
        XCTAssertTrue(state.isAsleep(now: 0, minute: 0))
        state.lock.startPause(seconds: 900, now: 0)
        XCTAssertEqual(Set(state.rules(now: 10, day: 1).values), [true])
        XCTAssertFalse(state.isAsleep(now: 10, minute: 0))
        state.spend(60, on: .instagram, watching: true, now: 10, day: 1)
        XCTAssertEqual(state.reels.used, 0)
        XCTAssertEqual(state.rules(now: 900, day: 1)["reels"], false)
    }

    func testSleepCrossesMidnight() {
        var sleep = Sleep(isOn: true, start: 23 * 60, end: 7 * 60)
        for (minute, asleep) in [(22 * 60 + 59, false), (23 * 60, true), (0, true), (7 * 60 - 1, true), (7 * 60, false)] {
            XCTAssertEqual(sleep.contains(minute: minute), asleep, "\(minute)")
        }
        sleep.end = sleep.start
        XCTAssertFalse(sleep.contains(minute: sleep.start))
        sleep = Sleep(isOn: true, start: 13 * 60, end: 14 * 60)
        XCTAssertTrue(sleep.contains(minute: 13 * 60 + 30))
        XCTAssertFalse(sleep.contains(minute: 14 * 60))
    }

    func testStatsKeepSevenDays() {
        var stats = Stats()
        for day in 1...10 { stats.add(60, to: day.isMultiple(of: 2) ? .youtube : .instagram, day: day) }
        XCTAssertEqual(stats.days.keys.sorted(), Array(4...10))
        XCTAssertEqual(stats.total(day: 10), 60)
    }

    func testSavedAndReadBack() throws {
        var state = AppState()
        _ = state.lock.set("123456", salt: Data([1]), derive: { _, s in s })
        state.lock.askEmergency(now: 4)
        state.spend(12.5, on: .youtube, watching: false, now: 0, day: 3)
        XCTAssertEqual(try JSONDecoder().decode(AppState.self, from: JSONEncoder().encode(state)), state)
    }
}

final class AddressTests: XCTestCase {
    /// Un téléphone déjà verrouillé doit garder son code quand TikTok arrive.
    func testOldStateStillLoads() throws {
        var json = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(AppState())) as? [String: Any])
        json["hideTikTok"] = nil
        let state = try JSONDecoder().decode(AppState.self, from: JSONSerialization.data(withJSONObject: json))
        XCTAssertEqual(state, AppState())
        XCTAssertEqual(state.rules(now: 0, day: 1)["tiktok"], false)
    }

    func testLinks() {
        let cases: [(String, Address)] = [
            ("https://www.instagram.com/direct/inbox/", .allow), ("https://instagram.com/", .allow),
            ("https://m.youtube.com/watch?v=1", .allow), ("https://youtu.be/abc", .allow), ("about:blank", .allow),
            ("https://www.tiktok.com/messages", .allow), ("https://vm.tiktok.com/ZN1/", .allow),
            ("https://accounts.google.com/v3/signin", .allow), ("https://consent.google.co.uk/m", .allow),
            ("https://m.facebook.com/login.php", .allow), ("https://www.facebook.com/v19.0/dialog/oauth", .allow),
            ("https://www.facebook.com/reel/123", .external), ("https://www.facebook.com/loginfake", .external),
            ("https://l.instagram.com/?u=https%3A%2F%2Fexemple.fr", .external), ("https://www.youtube.com/redirect?q=x", .external),
            ("https://www.tiktok.com/link/v2?target=x", .external), ("https://faux-tiktok.com/", .external),
            ("https://instagram.com.exemple.fr/", .external), ("https://fauxinstagram.com/", .external),
            ("https://accounts.google.exemple.fr/", .external), ("mailto:a@b.fr", .external),
            ("https://applink.instagram.com/reel/1", .block), ("instagram://app", .block), ("vnd.youtube://1", .block), ("snssdk1180://feed", .block), ("https://tiktok.onelink.me/x", .block), ("javascript:alert(1)", .block),
        ]
        for (url, expected) in cases { XCTAssertEqual(Address.decide(URL(string: url)!), expected, url) }
    }
}
