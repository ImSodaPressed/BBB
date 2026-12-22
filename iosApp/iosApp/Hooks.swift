import AVFoundation
import ComposeApp
import Speech
import UIKit
import Vision
import VisionKit

/// iPhone features the shared Kotlin app asks for (see MainViewController.kt → IosHooks).
/// Every callback is delivered on the main thread.
final class Hooks: NSObject, IosHooks {
    static let shared = Hooks()

    private let listener = SpeechListener()
    private var scanner: BarcodeScanner?
    private var camera: CameraPicker?

    // Kotlin calls these from button taps, so they're already on the main thread.
    func scanBarcode(callback: IosResult) {
        MainActor.assumeIsolated {
            guard let top = topViewController() else { return callback.failure(message: "no screen") }
            let s = BarcodeScanner { [weak self] code, error in
                self?.scanner = nil
                if let code = code { callback.success(value: code) } else if let error = error { callback.failure(message: error) }
            }
            scanner = s
            s.present(from: top)
        }
    }

    func startListening(oneShot: Bool, callback: IosSpeech) {
        listener.start(oneShot: oneShot, callback: callback)
    }

    func stopListening() {
        listener.stop()
    }

    func takePhoto(callback: IosResult) {
        MainActor.assumeIsolated {
            guard let top = topViewController() else { return callback.failure(message: "no screen") }
            let c = CameraPicker { [weak self] path, error in
                self?.camera = nil
                if let path = path { callback.success(value: path) } else if let error = error { callback.failure(message: error) }
            }
            camera = c
            c.present(from: top)
        }
    }

    /// Reads the text in a photo on the phone (Apple Vision, no internet). One line per piece of text:
    /// "left\ttop\theight\ttext", 0–1 of the picture with the origin at the top left.
    func readText(path: String, callback: IosResult) {
        DispatchQueue.global(qos: .userInitiated).async {
            guard let image = UIImage(contentsOfFile: path)?.cgImage else {
                DispatchQueue.main.async { callback.failure(message: "Couldn't open the photo.") }
                return
            }
            let request = VNRecognizeTextRequest()
            request.recognitionLevel = .accurate
            request.usesLanguageCorrection = false   // keep numbers exactly as printed
            do {
                try VNImageRequestHandler(cgImage: image, options: [:]).perform([request])
            } catch {
                DispatchQueue.main.async { callback.failure(message: "Couldn't read the photo.") }
                return
            }
            let lines: [String] = (request.results ?? []).compactMap { obs in
                guard let text = obs.topCandidates(1).first?.string else { return nil }
                let b = obs.boundingBox
                let top = 1 - b.origin.y - b.size.height
                return "\(b.origin.x)\t\(top)\t\(b.size.height)\t\(text.replacingOccurrences(of: "\t", with: " "))"
            }
            DispatchQueue.main.async { callback.success(value: lines.joined(separator: "\n")) }
        }
    }
}

@MainActor
func topViewController() -> UIViewController? {
    let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
    let window = scenes.flatMap { $0.windows }.first { $0.isKeyWindow } ?? scenes.first?.windows.first
    var top = window?.rootViewController
    while let p = top?.presentedViewController { top = p }
    return top
}

// MARK: - Barcode scanner (VisionKit, iOS 16+)

@MainActor
final class BarcodeScanner: NSObject, DataScannerViewControllerDelegate {
    private let done: (String?, String?) -> Void
    private var finished = false
    private weak var controller: DataScannerViewController?

    init(done: @escaping (String?, String?) -> Void) { self.done = done }

    func present(from parent: UIViewController) {
        guard DataScannerViewController.isSupported else {
            return finish(nil, "this iPhone can't scan barcodes (needs iOS 16 and a newer camera)")
        }
        guard DataScannerViewController.isAvailable else {
            return finish(nil, "camera access is off for BrokeBackBrothers. Turn it on in Settings → BrokeBackBrothers → Camera")
        }
        let vc = DataScannerViewController(
            recognizedDataTypes: [.barcode(symbologies: [.ean13, .ean8, .upce])],
            qualityLevel: .balanced,
            isHighFrameRateTrackingEnabled: false,
            isHighlightingEnabled: true
        )
        vc.delegate = self
        controller = vc
        let nav = UINavigationController(rootViewController: vc)
        vc.navigationItem.title = "Scan a barcode"
        vc.navigationItem.leftBarButtonItem = UIBarButtonItem(systemItem: .cancel, primaryAction: UIAction { [weak self] _ in
            self?.close(nil, nil)
        })
        nav.modalPresentationStyle = .fullScreen
        parent.present(nav, animated: true) {
            do { try vc.startScanning() } catch { self.close(nil, "couldn't start the camera") }
        }
    }

    func dataScanner(_ dataScanner: DataScannerViewController, didAdd addedItems: [RecognizedItem], allItems: [RecognizedItem]) {
        for item in addedItems {
            if case .barcode(let b) = item, let code = b.payloadStringValue, !code.isEmpty {
                UINotificationFeedbackGenerator().notificationOccurred(.success)
                close(code, nil)
                return
            }
        }
    }

    private func close(_ code: String?, _ error: String?) {
        controller?.stopScanning()
        if let nav = controller?.navigationController {
            nav.dismiss(animated: true) { self.finish(code, error) }
        } else {
            finish(code, error)
        }
    }

    private func finish(_ code: String?, _ error: String?) {
        guard !finished else { return }
        finished = true
        DispatchQueue.main.async { self.done(code, error) }
    }
}

// MARK: - Camera (meal photos)

@MainActor
final class CameraPicker: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
    private let done: (String?, String?) -> Void
    private static let maxPx: CGFloat = 1280

    init(done: @escaping (String?, String?) -> Void) { self.done = done }

    func present(from parent: UIViewController) {
        let picker = UIImagePickerController()
        picker.sourceType = UIImagePickerController.isSourceTypeAvailable(.camera) ? .camera : .photoLibrary
        picker.delegate = self
        parent.present(picker, animated: true)
    }

    func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
        picker.dismiss(animated: true)
        done(nil, nil)
    }

    func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
        picker.dismiss(animated: true)
        guard let image = info[.originalImage] as? UIImage else { return done(nil, "no photo") }
        // shrink and turn upright, then keep it in Documents/meal_photos
        let scale = min(1, CameraPicker.maxPx / max(image.size.width, image.size.height))
        let size = CGSize(width: image.size.width * scale, height: image.size.height * scale)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let small = UIGraphicsImageRenderer(size: size, format: format).image { _ in image.draw(in: CGRect(origin: .zero, size: size)) }
        guard let data = small.jpegData(compressionQuality: 0.85) else { return done(nil, "couldn't save the photo") }
        let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("meal_photos")
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let file = dir.appendingPathComponent("meal_\(Int(Date().timeIntervalSince1970 * 1000)).jpg")
        do {
            try data.write(to: file)
            done(file.path, nil)
        } catch {
            done(nil, "couldn't save the photo")
        }
    }
}

// MARK: - Speech

/// Listens with Apple's speech recognition. One-shot mode stops after a short pause (a food name);
/// meal mode keeps going through pauses until stop() or 8 seconds of silence.
final class SpeechListener {
    private let engine = AVAudioEngine()
    private let recognizer = SFSpeechRecognizer(locale: Locale(identifier: "en-US"))
    private var request: SFSpeechAudioBufferRecognitionRequest?
    private var task: SFSpeechRecognitionTask?
    private var callback: IosSpeech?
    private var text = ""
    private var silenceTimer: Timer?
    private var oneShot = false

    func start(oneShot: Bool, callback: IosSpeech) {
        cancel()
        self.oneShot = oneShot
        self.callback = callback
        text = ""
        SFSpeechRecognizer.requestAuthorization { status in
            DispatchQueue.main.async {
                guard status == .authorized else {
                    return self.fail("Speech recognition is off for BrokeBackBrothers. Turn it on in Settings → BrokeBackBrothers.")
                }
                AVAudioSession.sharedInstance().requestRecordPermission { granted in
                    DispatchQueue.main.async {
                        if granted { self.begin() } else { self.fail("Microphone access is off for BrokeBackBrothers. Turn it on in Settings → BrokeBackBrothers.") }
                    }
                }
            }
        }
    }

    func stop() {
        finish()
    }

    private func begin() {
        guard let recognizer = recognizer, recognizer.isAvailable else {
            return fail("Speech recognition isn't available right now. Type instead.")
        }
        do {
            let session = AVAudioSession.sharedInstance()
            try session.setCategory(.record, mode: .measurement, options: .duckOthers)
            try session.setActive(true, options: .notifyOthersOnDeactivation)
            let req = SFSpeechAudioBufferRecognitionRequest()
            req.shouldReportPartialResults = true
            request = req
            let input = engine.inputNode
            let format = input.outputFormat(forBus: 0)
            input.removeTap(onBus: 0)
            input.installTap(onBus: 0, bufferSize: 1024, format: format) { buffer, _ in req.append(buffer) }
            engine.prepare()
            try engine.start()
            task = recognizer.recognitionTask(with: req) { [weak self] result, error in
                DispatchQueue.main.async {
                    guard let self = self, self.callback != nil else { return }
                    if let result = result {
                        self.text = result.bestTranscription.formattedString
                        self.callback?.heard(text: self.text)
                        self.armTimer(after: self.oneShot ? 1.6 : 8)
                        if result.isFinal { self.finish() }
                    } else if error != nil {
                        self.finish()
                    }
                }
            }
            armTimer(after: oneShot ? 6 : 8)
        } catch {
            fail("Couldn't start the microphone.")
        }
    }

    private func armTimer(after seconds: TimeInterval) {
        silenceTimer?.invalidate()
        silenceTimer = Timer.scheduledTimer(withTimeInterval: seconds, repeats: false) { [weak self] _ in self?.finish() }
    }

    private func teardown() {
        silenceTimer?.invalidate()
        silenceTimer = nil
        if engine.isRunning { engine.stop() }
        engine.inputNode.removeTap(onBus: 0)
        request?.endAudio()
        task?.cancel()
        request = nil
        task = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
    }

    private func finish() {
        guard let cb = callback else { return }
        callback = nil
        teardown()
        cb.finished(text: text.trimmingCharacters(in: .whitespaces))
    }

    private func fail(_ message: String) {
        guard let cb = callback else { return }
        callback = nil
        teardown()
        cb.failure(message: message)
    }

    private func cancel() {
        callback = nil
        teardown()
    }
}
