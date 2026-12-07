import Shared
import UIKit
#if !targetEnvironment(simulator)
import MLKitObjectDetection
import MLKitObjectDetectionCommon
import MLKitVision
#endif

/// ML Kit object detection for photo missions. ML Kit for iOS ships no arm64 simulator binaries
/// (see the Podfile), so on the simulator photos are matched on their centre square only.
final class MLKitObjectFinder: NSObject, ObjectFinder {
    #if targetEnvironment(simulator)
    func find(photo: UIImage) -> [NSValue] { [] }
    #else
    private let detector: ObjectDetector = {
        let options = ObjectDetectorOptions()
        options.detectorMode = .singleImage
        options.shouldEnableMultipleObjects = true
        return ObjectDetector.objectDetector(options: options)
    }()

    /// Called off the main thread, as ML Kit's synchronous API requires.
    func find(photo: UIImage) -> [NSValue] {
        let image = VisionImage(image: photo)
        image.orientation = photo.imageOrientation
        let objects = (try? detector.results(in: image)) ?? []
        return objects.map { NSValue(cgRect: $0.frame) }
    }
    #endif
}
