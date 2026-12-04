import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView()
                .ignoresSafeArea()
                .background(Color(red: 0x0D / 255.0, green: 0x10 / 255.0, blue: 0x24 / 255.0))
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
