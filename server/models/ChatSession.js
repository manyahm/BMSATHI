const mongoose = require('mongoose');

const linkSchema = new mongoose.Schema(
  {
    label: { type: String, required: true },
    to: { type: String, required: true },
    external: { type: Boolean, default: false },
  },
  { _id: false },
);

const mapHighlightSchema = new mongoose.Schema(
  {
    floorKey: { type: String, required: true },
    floorName: { type: String, default: '' },
    roomId: { type: String, required: true },
    roomNo: { type: String, default: '' },
    label: { type: String, default: '' },
    blockName: { type: String, default: 'PJ Block (Platinum Jubilee Block)' },
    note: { type: String, default: '' },
  },
  { _id: false },
);

const messageSchema = new mongoose.Schema(
  {
    role: {
      type: String,
      enum: ['user', 'assistant'],
      required: true,
    },
    text: { type: String, required: true },
    links: { type: [linkSchema], default: [] },
    mapHighlights: { type: [mapHighlightSchema], default: [] },
    sources: { type: [String], default: [] },
    createdAt: { type: Date, default: Date.now },
  },
  { _id: true },
);

const chatSessionSchema = new mongoose.Schema(
  {
    userId: {
      type: mongoose.Schema.Types.ObjectId,
      ref: 'User',
      index: true,
      default: null,
    },
    clientKey: {
      type: String,
      index: true,
      default: null,
    },
    title: {
      type: String,
      default: 'New conversation',
      trim: true,
    },
    messages: {
      type: [messageSchema],
      default: [],
    },
  },
  { timestamps: true },
);

module.exports = mongoose.model('ChatSession', chatSessionSchema);
