// MongoDB initialization script
db = db.getSiblingDB('fast_notification_db');

// Create the database by inserting a dummy document
db.notes.insertOne({
  _id: "init",
  title: "Database Initialization",
  content: "This document initializes the database",
  userId: "system",
  active: false,
  notified: true,
  createdAt: new Date(),
  reminderTime: new Date()
});

// Create indexes for better performance
db.notes.createIndex({ "userId": 1 });
db.notes.createIndex({ "reminderTime": 1 });
db.notes.createIndex({ "userId": 1, "active": 1 });
db.notes.createIndex({ "reminderTime": 1, "active": 1, "notified": 1 });
db.notes.createIndex({ "reminderTime": 1, "active": 1, "notified": 1, "userId": 1 });

// Remove the initialization document
db.notes.deleteOne({_id: "init"});

print('Database initialized successfully');
