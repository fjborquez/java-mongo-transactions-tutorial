package org.example;

import com.mongodb.client.*;
import org.bson.Document;

import java.util.List;

import static com.mongodb.client.model.Filters.eq;

public class TransactionExample {
    public static void main(String[] args) {
        String uri ="mongodb://localhost:27017";
        try (MongoClient client = MongoClients.create(uri)) {
            MongoDatabase db = client.getDatabase("bank");
            MongoCollection<Document> accounts = db.getCollection("accounts");
            // Drop and re-create the collection with two example users
            accounts.drop();
            accounts.insertMany(List.of(
                    new Document("_id", 1).append("user", "Alice").append("balance", 1000),
                    new Document("_id", 2).append("user", "Bob").append("balance", 500)
            ));
            // Call the transaction logic
            transferFunds(client, 1, 2, 200);
        }
    }

    public static void transferFunds(MongoClient client, int fromId, int toId, int amount) {
        try (ClientSession session = client.startSession()) {
            // Callback api
            session.withTransaction(() -> {
                MongoCollection<Document> accounts = client.getDatabase("bank").getCollection("accounts");
                // Step 1: Read the sender’s account
                Document sender = accounts.find(session, eq("_id", fromId)).first();
                if (sender == null || sender.getInteger("balance") < amount) {
                    throw new RuntimeException("Insufficient funds or invalid sender.");
                }
                // Step 2: Deduct the amount from sender
                // In both MongoDB and the Java driver, $inc is the atomic increment operator.
                // Its purpose is to increase or decrease a numeric field's value by a specified amount.
                accounts.updateOne(session, eq("_id", fromId),
                        new Document("$inc", new Document("balance", -amount)));
                // Step 3: Credit the amount to receiver
                accounts.updateOne(session, eq("_id", toId),
                        new Document("$inc", new Document("balance", amount)));
                System.out.println("Transaction committed successfully.");
                return null; // Required by withTransaction
            });
        } catch (Exception e) {
            System.err.println("Transaction failed: " + e.getMessage());
        }
    }
}