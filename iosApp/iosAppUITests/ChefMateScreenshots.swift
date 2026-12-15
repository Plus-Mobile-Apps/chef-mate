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

    /// The title image: recipes as a photo grid.
    func test00RecipeGrid() {
        let app = launch(extraArguments: ["-screenshotGridView", "YES"])
        waitFor(app.staticTexts.matching(NSPredicate(format: "label IN %@", Self.recipeTitles)).firstMatch)
        snapshot("00_RecipeGrid")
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
        openTab(app, icon: "line.3.horizontal", index: 4)

        let manageFamily = app.buttons["more.manageFamily"]
        waitFor(manageFamily)
        manageFamily.tap()

        let family = app.staticTexts["The Rivera Family"]
        waitFor(family)
        family.tap()
        waitFor(app.staticTexts["Sam Rivera"])
        snapshot("06_Family")
    }

    func test07Browser() {
        let app = launch()
        openTab(app, icon: "globe", index: 3)
        waitFor(app.staticTexts["Rivera Family Kitchen"])
        snapshot("07_Browser")
    }

    // MARK: Helpers

    /// Titles `ScreenshotSeeder` gives the seeded recipes.
    private static let recipeTitles = [
        "Pasta Carbonara", "Margherita Pizza", "Beef Tacos",
        "Caesar Salad", "Chocolate Chip Cookies", "Chicken Curry",
    ]

    /// Taps a tab, whose title is localized. Depending on device and OS version the tab shows up
    /// as a tab bar button (iPhone) or as a button identified by its SF Symbol (the iPad tab bar
    /// at the top, which isn't a TabBar element), so take whichever appears. `index` is the tab's
    /// position: Recipes, Grocery, Meals, Browser, More.
    private func openTab(
        _ app: XCUIApplication,
        icon: String,
        index: Int,
        file: StaticString = #filePath,
        line: UInt = #line
    ) {
        let byIcon = app.buttons.matching(identifier: icon).firstMatch
        let tabBarButtons = app.tabBars.buttons
        let found = NSPredicate { _, _ in byIcon.exists || tabBarButtons.count > index }
        let result = XCTWaiter.wait(for: [XCTNSPredicateExpectation(predicate: found, object: nil)], timeout: 20)
        XCTAssertEqual(result, .completed, "Timed out waiting for the tab bar", file: file, line: line)
        if byIcon.exists {
            byIcon.tap()
        } else {
            tabBarButtons.element(boundBy: index).tap()
        }
    }

    private func launch(deepLink: String? = nil, extraArguments: [String] = []) -> XCUIApplication {
        let app = XCUIApplication()
        setupSnapshot(app)
        app.launchArguments += ["-screenshotMode"] + extraArguments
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
