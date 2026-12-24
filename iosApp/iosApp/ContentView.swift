import SwiftUI
import UIKit
import Shared

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ZStack {
            // Same as the launch screen, for the moment before Compose draws its first frame.
            Color("LaunchBackground")
            Image(decorative: "SplashIcon")
            ComposeView()
        }
        .ignoresSafeArea(.keyboard) // Compose handles the keyboard itself
        .ignoresSafeArea(.all)      // edge to edge
    }
}
