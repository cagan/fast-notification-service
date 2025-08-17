// MongoDB script to insert 1 million test notes
// Run with: mongosh fast_notification_db insert-million-notes.js

print("Starting to insert 1 million test notes...");
print("This may take several minutes...");

const batchSize = 10000;
const totalRecords = 1000000;
const batches = totalRecords / batchSize;

// Generate realistic user IDs
const userIds = [];
for (let i = 1; i <= 1000; i++) {
    userIds.push(`user_${i.toString().padStart(4, '0')}`);
}

// Sample note templates
const noteTitles = [
    "Meeting reminder",
    "Doctor appointment",
    "Birthday celebration",
    "Project deadline",
    "Call client",
    "Grocery shopping",
    "Exercise session",
    "Book reading",
    "Family dinner",
    "Travel booking",
    "Bill payment",
    "Car maintenance",
    "Study session",
    "Team standup",
    "Code review",
    "Database backup",
    "System update",
    "Performance check",
    "Security audit",
    "Monthly report"
];

const noteContents = [
    "Important meeting scheduled for today",
    "Don't forget to attend the appointment",
    "Celebrate with friends and family",
    "Complete the project before deadline",
    "Follow up with the client regarding proposal",
    "Buy groceries for the week",
    "30 minutes workout session",
    "Read 20 pages of the book",
    "Family gathering at 7 PM",
    "Book flight tickets for vacation",
    "Pay electricity and water bills",
    "Schedule car service appointment",
    "Prepare for upcoming exam",
    "Daily team sync meeting",
    "Review pull requests from team",
    "Backup production database",
    "Install latest security patches",
    "Monitor application performance",
    "Conduct security vulnerability scan",
    "Generate monthly analytics report"
];

let totalInserted = 0;
const startTime = new Date();

for (let batch = 0; batch < batches; batch++) {
    const documents = [];
    
    for (let i = 0; i < batchSize; i++) {
        const now = new Date();
        const reminderTime = new Date(now.getTime() + Math.random() * 365 * 24 * 60 * 60 * 1000); // Random time within next year
        const createdAt = new Date(now.getTime() - Math.random() * 30 * 24 * 60 * 60 * 1000); // Random time within last 30 days
        
        const titleIndex = Math.floor(Math.random() * noteTitles.length);
        const contentIndex = Math.floor(Math.random() * noteContents.length);
        const userIndex = Math.floor(Math.random() * userIds.length);
        
        documents.push({
            userId: userIds[userIndex],
            title: noteTitles[titleIndex],
            content: noteContents[contentIndex],
            reminderTime: reminderTime,
            active: Math.random() > 0.1, // 90% active
            notified: false, // All notifications pending
            processing: false,
            createdAt: createdAt,
            updatedAt: createdAt
        });
    }
    
    // Insert batch
    const result = db.notes.insertMany(documents, { ordered: false });
    totalInserted += result.insertedIds ? Object.keys(result.insertedIds).length : 0;
    
    if ((batch + 1) % 10 === 0) {
        const progress = ((batch + 1) / batches * 100).toFixed(1);
        const elapsed = (new Date() - startTime) / 1000;
        const estimatedTotal = elapsed / (batch + 1) * batches;
        const remaining = estimatedTotal - elapsed;
        
        print(`Progress: ${progress}% (${totalInserted} records) - Elapsed: ${elapsed.toFixed(1)}s - Remaining: ${remaining.toFixed(1)}s`);
    }
}

const endTime = new Date();
const totalTime = (endTime - startTime) / 1000;

print(`\n✅ Successfully inserted ${totalInserted} notes in ${totalTime.toFixed(2)} seconds`);
print(`📊 Average: ${(totalInserted / totalTime).toFixed(0)} records/second`);
print(`📈 Collection count: ${db.notes.countDocuments()}`);

// Create additional indexes for performance
print("\n🔧 Creating performance indexes...");

db.notes.createIndex({ "userId": 1, "active": 1 });
db.notes.createIndex({ "reminderTime": 1, "active": 1, "notified": 1 });
db.notes.createIndex({ "reminderTime": 1, "active": 1, "notified": 1, "userId": 1 });
db.notes.createIndex({ "createdAt": 1 });
db.notes.createIndex({ "active": 1, "notified": 1 });

print("✅ Indexes created successfully");

// Show some statistics
print("\n📊 Database Statistics:");
print(`Total notes: ${db.notes.countDocuments()}`);
print(`Active notes: ${db.notes.countDocuments({ active: true })}`);
print(`Notified notes: ${db.notes.countDocuments({ notified: true })}`);
print(`Pending notifications: ${db.notes.countDocuments({ active: true, notified: false })}`);
print(`Notes ready for notification (next 24h): ${db.notes.countDocuments({ 
    active: true, 
    notified: false, 
    reminderTime: { 
        $gte: new Date(), 
        $lte: new Date(Date.now() + 24 * 60 * 60 * 1000) 
    } 
})}`);

print("\n🎉 Million notes insertion completed!");