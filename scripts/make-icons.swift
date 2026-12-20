// Makes the Android adaptive-icon foreground (5 densities) and a 512 px
// Play Store icon from the iOS app's 1024 px icon. Uses only macOS's own
// Core Graphics. Rerun it when the iOS icon changes, from this repo's root:
//
//   swift scripts/make-icons.swift \
//     ../Tuner/Tuner/Resources/Assets.xcassets/AppIcon.appiconset/GuitarTuner-AppIcon.png \
//     app/src/main/res store/play-icon-512.png
//
// The background layer is the colour ic_launcher_background (#08090D, the
// iOS tile's colour) in app/src/main/res/values/ic_launcher_background.xml.
import CoreGraphics
import ImageIO
import Foundation
import UniformTypeIdentifiers

let args = CommandLine.arguments
let src = CGImageSourceCreateImageAtIndex(CGImageSourceCreateWithURL(URL(fileURLWithPath: args[1]) as CFURL, nil)!, 0, nil)!
let n = src.width
let srgb = CGColorSpace(name: CGColorSpace.sRGB)!
let info = CGImageAlphaInfo.premultipliedLast.rawValue

// 1. The artwork with everything outside the tile's interior (black
//    surround and the lighter rim) faded out, so the background layer's
//    colour shows there instead.
var px = [UInt8](repeating: 0, count: n * n * 4)
let ctx = CGContext(data: &px, width: n, height: n, bitsPerComponent: 8, bytesPerRow: n * 4, space: srgb, bitmapInfo: info)!
ctx.draw(src, in: CGRect(x: 0, y: 0, width: n, height: n))
let inset = 72.0, radius = 170.0, feather = 28.0        // in source pixels (tile edge is ~40 px in)
let lo = inset, hi = Double(n) - inset
for y in 0..<n { for x in 0..<n {
    // Signed distance from the rounded rectangle (negative inside).
    let px_ = Double(x) + 0.5, py = Double(y) + 0.5
    let qx = max(lo + radius - px_, px_ - (hi - radius), 0)
    let qy = max(lo + radius - py, py - (hi - radius), 0)
    let outside = (qx * qx + qy * qy).squareRoot() - radius
    let inner = min(max(lo + radius - px_, px_ - (hi - radius)), max(lo + radius - py, py - (hi - radius)))
    let d = (qx > 0 || qy > 0) ? outside : max(inner, -radius) - radius   // rough inside distance
    let alpha = min(max(0.5 - d / feather, 0), 1)        // 1 inside, fading to 0 over `feather`
    let i = (y * n + x) * 4
    for c in 0..<4 { px[i + c] = UInt8((Double(px[i + c]) * alpha).rounded()) }
}}
let art = ctx.makeImage()!

func save(_ image: CGImage, _ path: String) {
    try! FileManager.default.createDirectory(atPath: (path as NSString).deletingLastPathComponent, withIntermediateDirectories: true)
    let dest = CGImageDestinationCreateWithURL(URL(fileURLWithPath: path) as CFURL, UTType.png.identifier as CFString, 1, nil)!
    CGImageDestinationAddImage(dest, image, nil)
    precondition(CGImageDestinationFinalize(dest))
}

func render(size: Int, artSize: Double, background: CGColor?) -> CGImage {
    let c = CGContext(data: nil, width: size, height: size, bitsPerComponent: 8, bytesPerRow: 0, space: srgb, bitmapInfo: info)!
    c.interpolationQuality = .high
    if let background { c.setFillColor(background); c.fill(CGRect(x: 0, y: 0, width: size, height: size)) }
    let o = (Double(size) - artSize) / 2
    c.draw(art, in: CGRect(x: o, y: o, width: artSize, height: artSize))
    return c.makeImage()!
}

// 2. Adaptive foreground: 108 dp canvas, artwork 76 dp, so the red tick tips
//    (43% of the side from the centre) stay inside the 66 dp safe circle.
for (folder, scale) in [("mdpi", 1.0), ("hdpi", 1.5), ("xhdpi", 2.0), ("xxhdpi", 3.0), ("xxxhdpi", 4.0)] {
    let size = Int(108 * scale)
    save(render(size: size, artSize: 76 * scale, background: nil),
         "\(args[2])/mipmap-\(folder)/ic_launcher_foreground.png")
}

// 3. Play Store: 512 px, square and opaque (Play rounds the corners itself),
//    the tile colour behind the artwork at its iOS proportions.
let tile = CGColor(srgbRed: 8/255, green: 9/255, blue: 13/255, alpha: 1)
save(render(size: 512, artSize: 512, background: tile), args[3])
print("done")
