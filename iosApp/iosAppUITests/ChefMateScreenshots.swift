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
        waitFor(app.staticTexts["Pasta Carbonara"])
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
        // More is the last tab. Its title is localized, so pick it by position.
        let tabs = app.tabBars.buttons
        waitFor(tabs.firstMatch)
        tabs.element(boundBy: tabs.count - 1).tap()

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
