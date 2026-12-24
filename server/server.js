const express = require('express');
const cors = require('cors');
const dotenv = require('dotenv');
dotenv.config();

const connectDB = require('./config/db');
const dataRoutes = require('./routes/dataRoutes');
const facultyRoutes = require('./routes/facultyRoutes');
const chatRoutes = require('./routes/chatRoutes');
const navigationRoutes = require('./routes/navigationRoutes');
const authRoutes = require('./routes/authRoutes');
const { seedAll } = require('./services/seedService');
const { warmCacheFromDb } = require('./services/dataCache');

const app = express();

app.use(cors());
app.use(express.json({ limit: '2mb' }));

app.use('/api/auth', authRoutes);
app.use('/api/navigation', navigationRoutes);
app.use('/api/faculty', facultyRoutes);
app.use('/api/chat', chatRoutes);
app.use('/api', dataRoutes);

app.get('/', (req, res) => {
  res.json({ message: 'Welcome to BMSathi Backend!' });
});

app.get('/api/test', (req, res) => {
  res.json({ success: true, message: 'BMSathi API is working!' });
});

const startServer = async () => {
  const PORT = process.env.PORT || 5000;
  // Start listening immediately so frontend never hangs during DB warmup
  app.listen(PORT, () => {
    console.log(`BMSathi server running on port ${PORT}`);
  });

  const connected = await connectDB();
  if (connected) {
    try {
      const seeded = await seedAll({ force: false, syncWeb: true });
      seeded
        .filter((s) => !s.skipped)
        .forEach((s) => console.log(`Auto-seeded ${s.name}: ${s.count} records`));
      await warmCacheFromDb();
      console.log('In-memory cache warmed from MongoDB.');
    } catch (error) {
      console.warn('Cache warmup warning:', error.message);
    }
  }
};

startServer();
