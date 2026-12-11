# MealSPP — শুরু করার নির্দেশনা

এই ZIP-টি Extract করলে `pom.xml`, `src/`, `Dockerfile.vercel` এবং `vercel.json` সরাসরি একই মূল ফোল্ডারে পাবে। GitHub-এ Upload করার সময় এই ফোল্ডারের **ভেতরের সব ফাইল ও ফোল্ডার** repository root-এ Upload করবে; ZIP ফাইলটিকে নিজে Upload করলে GitHub সেটি Extract করবে না।

## Vercel-এ Deploy

1. ZIP Extract করো।
2. Extract করা ফোল্ডারের ভেতরের সব ফাইল GitHub repository-র root-এ Upload করো। `pom.xml` যেন repository root-এ থাকে।
3. Vercel Dashboard → Add New → Project → GitHub repository Import করো।
4. Root Directory `.` রাখো। Framework/Build preset Container হওয়া উচিত; `vercel.json`-এ সেটি দেওয়া আছে।
5. Project Settings → Environment Variables-এ `.env.example`-এ দেখানো ভ্যারিয়েবলগুলো যোগ করো। নিজের PostgreSQL database-এর আসল তথ্য বসাবে। Placeholder 그대로 রেখো না।
6. Deploy করো এবং Build Logs-এ Maven build/test সফল হয়েছে কি না দেখো।
7. Live URL খুলে প্রথম Admin account দিয়ে Login, member creation, meal entry, deposit ও report পরীক্ষা করো।

## গুরুত্বপূর্ণ

- Production-এ PostgreSQL database আবশ্যক। H2 in-memory database ব্যবহার করবে না।
- `MEAL_BOOTSTRAP_ADMIN_PASSWORD` কমপক্ষে ১২ অক্ষরের এবং অন্য কোথাও ব্যবহার না করা password দেবে।
- কোনো database password বা admin password GitHub-এ Upload করবে না; শুধু Vercel Environment Variables-এ দেবে।
- প্রথম সফল Admin login-এর পর `MEAL_BOOTSTRAP_ADMIN_USERNAME` ও `MEAL_BOOTSTRAP_ADMIN_PASSWORD` Vercel থেকে সরিয়ে আবার Deploy করবে।
- `.github/` ফোল্ডার না থাকলেও সমস্যা নেই। GitHub Actions এই Deploy-এর জন্য প্রয়োজন নেই।
- Build Log-এ error এলে সেই error-এর screenshot/text দেখে ঠিক করতে হবে; Deploy সফল হয়েছে বলে ধরে নেওয়া যাবে না।
