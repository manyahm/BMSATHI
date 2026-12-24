const mongoose = require('mongoose');

const BMSCE_EMAIL_REGEX = /^[^\s@]+@bmsce\.ac\.in$/i;

const userSchema = new mongoose.Schema(
  {
    name: {
      type: String,
      required: [true, 'Full name is required'],
      trim: true,
      minlength: [2, 'Name must be at least 2 characters'],
      maxlength: [100, 'Name must be under 100 characters'],
    },
    email: {
      type: String,
      required: [true, 'College email is required'],
      unique: true,
      lowercase: true,
      trim: true,
      validate: {
        validator: (v) => BMSCE_EMAIL_REGEX.test(v),
        message: 'Only @bmsce.ac.in college emails are allowed',
      },
    },
    passwordHash: {
      type: String,
      required: true,
    },
    role: {
      type: String,
      enum: ['student', 'admin'],
      default: 'student',
    },
    department: {
      type: String,
      trim: true,
      default: '',
    },
    semester: {
      type: Number,
      min: 1,
      max: 8,
      default: null,
    },
  },
  { timestamps: true },
);

userSchema.methods.toSafeObject = function () {
  return {
    id: String(this._id),
    name: this.name,
    email: this.email,
    role: this.role,
    department: this.department || '',
    semester: this.semester || null,
    createdAt: this.createdAt,
  };
};

module.exports = mongoose.model('User', userSchema);
module.exports.BMSCE_EMAIL_REGEX = BMSCE_EMAIL_REGEX;
