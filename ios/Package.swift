// swift-tools-version:5.9
// Sert seulement à tester la logique sans iPhone : `swift test`. L'app se compile avec SansReels.xcodeproj.
import PackageDescription

let package = Package(
    name: "SansReelsCore",
    platforms: [.iOS(.v17), .macOS(.v14)],
    targets: [
        .target(name: "SansReelsCore", path: "SansReels/Core"),
        .testTarget(name: "SansReelsCoreTests", dependencies: ["SansReelsCore"], path: "Tests"),
    ]
)
