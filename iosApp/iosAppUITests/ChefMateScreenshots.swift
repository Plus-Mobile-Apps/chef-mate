import XCTest

/// App Store screenshots, captured by fastlane `snapshot` (`bundle exec fastlane ios screenshots`).
///
/// Every test launches the app in screenshot mode (`-screenshotMode`): a debug-only app graph with
/// an in-memory database seeded by `ScreenshotSeeder`, a signed-in fake user and no backend. Seeded
/// text (recipe titles, the family name) is fixed English, so the waits below don't depend on the
/// device language. Screens are opened with `-screenshotDeepLink` where a deep link exists, so a
/// test only taps where it has to.
///
/// The number prefix of each snapshot name sets the order in App Store Connect.
@MainActor
final class ChefMateScreenshots: XCTestCase {

    override func setUp() {
        super.setUp()
        continueAfterFailure = false
    }

    func test01RecipeList() {
        let app = launch()
        // Any seeded title: the list sorts newest first, so the first recipe seeded ends up below
        // the fold, where its row isn't in the accessibility tree.
        waitFor(app.staticTexts.matching(NSPredicate(format: "label IN %@", Self.recipeTitles)).firstMatch)
        snapshot("01_RecipeList")
    }

    func test02RecipeDetail() {
        let app = launch(deepLink: "chefmate://recipe/1")
        waitFor(app.buttons["recipeDetail.cookMode"])
        snapshot("02_RecipeDetail")
    }

    func test03CookMode() {
        let app = launch(deepLink: "chefmate://recipe/1")
        let cookMode = app.buttons["recipeDetail.cookMode"]
        waitFor(cookMode)
        cookMode.tap()
        // Cook mode is a full-screen cover; recipe detail stays in the tree underneath it.
        waitFor(app.buttons["cookMode.close"])
        snapshot("03_CookMode")
    }

    func test04MealPlanner() {
        let app = launch(deepLink: "chefmate://meal-planner")
        waitFor(app.staticTexts["Pasta Carbonara"])
        snapshot("04_MealPlanner")
    }

    func test05GroceryList() {
        let app = launch(deepLink: "chefmate://groceries")
        waitFor(app.staticTexts["Spaghetti"])
        snapshot("05_GroceryList")
    }

    func test06Family() {
        let app = launch()
        openMoreTab(app)

        let manageFamily = app.buttons["more.manageFamily"]
        waitFor(manageFamily)
        manageFamily.tap()

        let family = app.staticTexts["The Rivera Family"]
        waitFor(family)
        family.tap()
        waitFor(app.staticTexts["Sam Rivera"])
        snapshot("06_Family")
    }

    // MARK: Helpers

    /// Titles `ScreenshotSeeder` gives the seeded recipes.
    private static let recipeTitles = [
        "Pasta Carbonara", "Margherita Pizza", "Beef Tacos",
        "Caesar Salad", "Chocolate Chip Cookies", "Chicken Curry",
    ]

    /// Taps the More tab, whose title is localized. Depending on device and OS version the tab
    /// shows up as a tab bar button (iPhone) or as a button identified by its SF Symbol (the iPad
    /// tab bar at the top, which isn't a TabBar element), so take whichever appears.
    private func openMoreTab(_ app: XCUIApplication, file: StaticString = #filePath, line: UInt = #line) {
        let byIcon = app.buttons.matching(identifier: "line.3.horizontal").firstMatch
        let tabBarButtons = app.tabBars.buttons
        let found = NSPredicate { _, _ in byIcon.exists || tabBarButtons.count > 0 }
        let result = XCTWaiter.wait(for: [XCTNSPredicateExpectation(predicate: found, object: nil)], timeout: 20)
        XCTAssertEqual(result, .completed, "Timed out waiting for the tab bar", file: file, line: line)
        if byIcon.exists {
            byIcon.tap()
        } else {
            // More is the last tab.
            tabBarButtons.element(boundBy: tabBarButtons.count - 1).tap()
        }
    }

    private func launch(deepLink: String? = nil) -> XCUIApplication {
        let app = XCUIApplication()
        setupSnapshot(app)
        app.launchArguments += ["-screenshotMode"]
        if let deepLink {
            app.launchArguments += ["-screenshotDeepLink", deepLink]
        }
        app.launch()
        return app
    }

    private func waitFor(
        _ element: XCUIElement,
        timeout: TimeInterval = 20,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        XCTAssertTrue(
            element.waitForExistence(timeout: timeout),
            "Timed out waiting for \(element)",
            file: file,
            line: line
        )
    }
}
