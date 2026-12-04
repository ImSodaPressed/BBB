import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .background(Color(red: 0x1E / 255.0, green: 0x14 / 255.0, blue: 0x0E / 255.0))
                .preferredColorScheme(.dark)
        }
    }
}

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(hooks: Hooks.shared)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
