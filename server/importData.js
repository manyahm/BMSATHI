const dns = require('dns');
dns.setServers(['8.8.8.8', '1.1.1.1']);
const mongoose = require('mongoose');
require('dotenv').config();

const { seedAll } = require('./services/seedService');

async function importData() {
  try {
    await mongoose.connect(process.env.MONGO_URI);
    console.log('MongoDB Connected for Data Import');

    const results = await seedAll({ force: true, syncWeb: true });
    results.forEach((r) => {
      console.log(`${r.name}: ${r.count} records ${r.skipped ? '(kept existing)' : 'imported'}`);
    });

    console.log('All BMSathi data & navigation maps imported successfully!');
  } catch (error) {
    console.error('Import Error:', error.message);
    process.exitCode = 1;
  } finally {
    if (mongoose.connection.readyState !== 0) {
      await mongoose.disconnect();
    }
  }
}

importData();
