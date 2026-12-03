import AppCore
import Domain
import Foundation
import Networking

// Sprint: three minutes, as many questions as you can (port of
// web/src/app/sprint/sprint-client.tsx). Right answers in a row build a
// combo: ×2 from the third, ×3 from the sixth; a wrong answer or a skip
// resets it. The server checks every answer and keeps a weekly board.
@MainActor
@Observable
public final class SprintViewModel {
    public enum Stage: Equatable {
        case pick
        case count(Int) // 3, 2, 1, then 0 = GO
        case run
        case done
    }

    public enum Phase: Equatable { case question, submitting, reveal }

    public var subject: SprintSubject = .aptitude {
        didSet { Task { await loadBoard() } }
    }
    public private(set) var stage: Stage = .pick
    public private(set) var state: SprintState?
    public private(set) var deadline = Date()
    public private(set) var total: TimeInterval = 180
    public private(set) var phase: Phase = .question
    public private(set) var chosen: Int?
    public private(set) var reveal: SprintAnswerResult?
    // "+20" or "✕" floating up from the score after an answer.
    public private(set) var pop: (id: Int, text: String, good: Bool)?
    public private(set) var boards: [SprintSubject: SprintBoard] = [:]
    public private(set) var error: String?

    private let api: any APIClient
    private let router: AppRouter
    private var ending = false
    private var pops = 0

    public init(api: any APIClient, router: AppRouter) {
        self.api = api
        self.router = router
    }

    public var board: SprintBoard? { boards[subject] }
    public var combo: Int { state?.combo ?? 0 }
    public var multiplier: Int { SprintState.multiplier(combo) }

    public func loadBoard() async {
        do { boards[subject] = try await api.sprintBoard(subject) } catch {}
    }

    // 3, 2, 1, then the run starts (its clock starts on the server).
    public func start() async {
        error = nil
        ending = false
        for n in stride(from: 3, through: 0, by: -1) {
            stage = .count(n)
            try? await Task.sleep(for: .milliseconds(n == 0 ? 350 : 650))
        }
        do {
            let s = try await api.sprintStart(subject)
            show(s)
        } catch {
            self.error = error.localizedDescription
            stage = .pick
        }
    }

    private func show(_ s: SprintState) {
        state = s
        if s.done {
            stage = .done
            boards[s.subject] = nil
            Task { await loadBoard() }
        } else {
            if stage != .run {
                total = max(1, Double(s.remainingMs ?? 180_000) / 1000)
                deadline = Date().addingTimeInterval(total)
            }
            stage = .run
        }
    }

    // A nil choice is a skip.
    public func answer(_ choice: Int?) async {
        guard phase == .question, let s = state, let q = s.question, !ending else { return }
        chosen = choice
        phase = .submitting
        do {
            let r = try await api.sprintAnswer(s.runId, idx: q.idx, choice: choice)
            if let res = r.result, !res.skipped {
                reveal = res
                phase = .reveal
                pops += 1
                pop = (pops, res.correct ? "+\(res.points)" : "✕", res.correct)
                // A short look at the answer, quicker when you got it right.
                try? await Task.sleep(for: .milliseconds(res.correct ? 320 : 700))
            }
            chosen = nil
            reveal = nil
            phase = .question
            show(r.state)
        } catch {
            self.error = error.localizedDescription
            phase = .question
        }
    }

    // The clock ran out on the phone, or you quit.
    public func finish() async {
        guard !ending, let s = state, !s.done else { return }
        ending = true
        do { show(try await api.sprintFinish(s.runId)) } catch { self.error = error.localizedDescription }
    }

    public func again() { Task { await start() } }
    public func pick() { stage = .pick }
    public func close() { router.close() }
}
