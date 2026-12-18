package com.cst3492.ticket.auth;

public class UserView {

    private long id;
    private String username;
    private String displayName;
    private Role role;

    public UserView() {
    }

    public static UserView from(SessionUser user) {
        UserView view = new UserView();
        view.id = user.id();
        view.username = user.username();
        view.displayName = user.displayName();
        view.role = user.role();
        return view;
    }

    public static UserView from(User user) {
        UserView view = new UserView();
        view.id = user.getId();
        view.username = user.getUsername();
        view.displayName = user.getDisplayName();
        view.role = user.getRole();
        return view;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }
}
