package org.example.javamessenger;

public final class NavigationState {
    private static String searchText = "";
    private static int selectedUserId;

    private NavigationState() {}

    public static String getSearchText() {
        return searchText;
    }

    public static void setSearchText(String searchText) {
        NavigationState.searchText = searchText == null ? "" : searchText;
    }

    public static int getSelectedUserId() {
        return selectedUserId;
    }

    public static void setSelectedUserId(int selectedUserId) {
        NavigationState.selectedUserId = selectedUserId;
    }

    public static int takeSelectedUserId() {
        int userId = selectedUserId;
        selectedUserId = 0;
        return userId;
    }
}
