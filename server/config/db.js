const dns = require('dns');
dns.setServers(['8.8.8.8', '1.1.1.1']);
const mongoose = require('mongoose');

const connectDB = async () => {
  try {
    await mongoose.connect(process.env.MONGO_URI, {
      serverSelectionTimeoutMS: 4500,
      connectTimeoutMS: 5000,
    });
    console.log('MongoDB Connected Successfully!');
    return true;
  } catch (error) {
    console.warn('MongoDB Atlas unavailable (using local cache fallback):', error.message);
    return false;
  }
};

module.exports = connectDB;
