package expects

import platform.Foundation.NSString
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.popoverPresentationController

class IOSShareService : ShareService {
    override fun share(title: String, text: String) {
        val activityItems = listOf<Any>(text as NSString)
        
        val activityViewController = UIActivityViewController(
            activityItems = activityItems,
            applicationActivities = null
        )

        val rootViewController = UIApplication.sharedApplication.keyWindow?.rootViewController
        // An iPad shows the sheet as a popover and crashes without an anchor
        activityViewController.popoverPresentationController?.sourceView = rootViewController?.view
        rootViewController?.presentViewController(
            activityViewController,
            animated = true,
            completion = null
        )
    }
}

actual fun getShareService(): ShareService = IOSShareService()
