import Foundation
import ComposeApp
import FirebaseAnalytics
import FirebaseCrashlytics

/// Sends what the shared code tracks to Firebase. The shared `IOSAnalyticsTracker` decides on names and parameters.
class FirebaseAnalyticsHelper: PlatformsIosAnalyticsSink {

    func logScreenView(screenName: String) {
        Analytics.logEvent(AnalyticsEventScreenView, parameters: [
            AnalyticsParameterScreenName: screenName,
            AnalyticsParameterScreenClass: screenName
        ])
    }

    func logEvent(name: String, parameters: [String: Any]) {
        Analytics.logEvent(name, parameters: parameters)
    }

    func setUserProperty(name: String, value: String) {
        Analytics.setUserProperty(value, forName: name)
    }

    func recordError(message: String, info: [String: String]) {
        let error = NSError(
            domain: "com.alirezaiyan.vokab",
            code: -1,
            userInfo: info.merging([NSLocalizedDescriptionKey: message]) { _, new in new }
        )
        Crashlytics.crashlytics().record(error: error)
    }
}
