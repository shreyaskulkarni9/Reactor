package repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import models.User;

public class UserRepository {
    private final Map<Integer, User> users = new HashMap<>();

    public synchronized boolean create(User user) {
        if (users.containsKey(user.getId())) return false;

        User copy = new User(
            user.getId(),
            user.getName(),
            user.getAge()
        );

        users.put(copy.getId(), copy);
        return true;
    }

    public synchronized User findById(int id) {
        User user = users.get(id);

        if (user == null) return null;

        return new User(
            user.getId(),
            user.getName(),
            user.getAge()
        );
    }

    public synchronized boolean update(int id, User updatedUser) {
        if (!users.containsKey(id)) return false;

        User copy = new User(
            id,
            updatedUser.getName(),
            updatedUser.getAge()
        );

        users.put(id, copy);
        return true;
    }

    public synchronized boolean delete(int id) {
        return users.remove(id) != null;
    }
    public synchronized List<User> findAll() {
        List<User> result = new ArrayList<>();

        for (User user : users.values()) {
            result.add(new User(
                user.getId(),
                user.getName(),
                user.getAge()
            ));
        }
        return result;
    }
}