// ============================================
// Firebase Configuration
// ============================================

import { initializeApp } from 'firebase/app';
import { getFirestore } from 'firebase/firestore';
import { getAuth, signInAnonymously } from 'firebase/auth';

const firebaseConfig = {
  apiKey: "AIzaSyBWr91ecVAJuJ_6oatkHhYYpDDsG3ukzXE",
  authDomain: "st-para.firebaseapp.com",
  projectId: "st-para",
  storageBucket: "st-para.firebasestorage.app",
  messagingSenderId: "541277853340",
  appId: "1:541277853340:android:691f7be950ecf3ffa6ff59"
};

const app = initializeApp(firebaseConfig);
export const db = getFirestore(app);
export const auth = getAuth(app);

// Anonymous sign in function
export const signInAsGuest = () => signInAnonymously(auth);

export default app;