import SwiftUI
import ComposeApp

/// Native view for a tab's content (iOS tab bar, macOS sidebar), or its Compose screen until that tab is redesigned.
struct TabChildView: View {
    let child: BottomNavBlocChild

    var body: some View {
        switch child {
        case let recipes as BottomNavBlocChild.RecipeList:
            RecipeListView(bloc: recipes.bloc)
        case let grocery as BottomNavBlocChild.GroceryList:
            GroceryListView(bloc: grocery.bloc)
        case let settings as BottomNavBlocChild.Settings:
            MoreView(bloc: settings.bloc)
        case let browser as BottomNavBlocChild.Browser:
            BrowserRootView(bloc: browser.bloc)
        case let meals as BottomNavBlocChild.Meals:
            MealPlanView(bloc: meals.bloc)
        default:
            ComposeScreenHost(screen: child.bloc, edges: .top)
        }
    }
}

extension BottomNavBlocTab {
    var title: String {
        switch self {
        case .recipes: ComposeStrings["tab_recipes"]
        case .groceries: ComposeStrings["tab_grocery"]
        case .meals: ComposeStrings["tab_meals"]
        case .browser: ComposeStrings["tab_browser"]
        default: ComposeStrings["tab_more"]
        }
    }

    var systemImage: String {
        switch self {
        case .recipes: "list.bullet"
        case .groceries: "cart"
        case .meals: "calendar"
        case .browser: "globe"
        default: "line.3.horizontal"
        }
    }
}
