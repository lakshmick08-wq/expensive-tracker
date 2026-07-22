# 💸 Expense Tracker

A clean, modern **Expense Tracker** web application with a Java backend model.

## Project Structure

```
Expense-Tracker/
│
├── index.html              ← Main HTML entry point
├── css/
│   └── style.css           ← Light-theme stylesheet (Poppins, responsive)
├── js/
│   ├── script.js           ← App controller + ExpenseService logic
│   ├── storage.js          ← LocalStorage abstraction (StorageService)
│   └── chart.js            ← Chart.js pie chart manager (ChartManager)
├── java/
│   ├── Expense.java        ← Expense model (id, name, amount, category, date)
│   ├── ExpenseService.java ← Business logic (add, delete, totals, categories)
│   └── FileUtil.java       ← CSV file persistence (save, read, update)
└── README.md
```

---

## Features

| Feature | Description |
|---|---|
| **Expense Form** | Name, Amount, Category dropdown, Date picker with full validation |
| **Summary Cards** | Total Expenses · This Month · Top Category |
| **Expense Table** | Sortable by date & amount, Delete per row |
| **Pie Chart** | Category-wise breakdown via Chart.js, live updates |
| **LocalStorage** | Data persists across page refreshes |
| **Responsive** | Desktop (4-col form), Tablet (2-col), Mobile (1-col stacked) |
| **Toast Alerts** | Feedback on add / delete actions |

---

## Running the Web App

> No build step needed — it's plain HTML/CSS/JS.

**Option 1 — VS Code Live Server**
1. Open the project folder in VS Code
2. Right-click `index.html` → **Open with Live Server**

**Option 2 — Python HTTP Server**
```bash
cd expense-tracker
python -m http.server 8080
# Open http://localhost:8080
```

**Option 3 — Node.js `serve`**
```bash
npx serve .
```

---

## Running the Java Backend

> The Java files are a backend model/service layer. They do not connect to the browser directly but can be integrated via a REST API (e.g., Spring Boot).

### Compile & Run Smoke Test
```bash
cd expense-tracker
javac java/Expense.java java/ExpenseService.java java/FileUtil.java
java java.FileUtil
```

This will create `data/expenses.csv` with sample data and print a summary.

---

## Categories

| Category | Emoji |
|---|---|
| Food | 🍔 |
| Travel | ✈️ |
| Shopping | 🛍️ |
| Bills | 💡 |
| Health | 🏥 |
| Education | 📚 |
| Others | 📦 |

---

## Design Tokens

| Token | Value |
|---|---|
| Background | `#f5f7fa` |
| Card | `#ffffff` |
| Primary Button | `#4f8dfd` |
| Button Hover | `#3b78e7` |
| Text | `#333333` |
| Border | `#dcdcdc` |
| Border Radius | `10px` |
| Card Shadow | `0 2px 8px rgba(0,0,0,0.08)` |
| Font | Poppins, sans-serif |

---

## Data Storage (JS)

All expense data is saved in **browser LocalStorage** under the key `expense_tracker_data`.

| Function | Description |
|---|---|
| `StorageService.getAll()` | Returns all expenses |
| `StorageService.add(expense)` | Appends a new expense |
| `StorageService.remove(id)` | Deletes by ID |
| `StorageService.save(arr)` | Overwrites entire store |
| `StorageService.clear()` | Wipes all data |

---

## Java Backend (File-based)

Data is persisted to `data/expenses.csv` in CSV format:

```
id,name,amount,category,date
exp-abc123,Grocery,450.00,Food,2025-06-20
```

| Class | Responsibility |
|---|---|
| `Expense.java` | Data model with CSV serialization |
| `ExpenseService.java` | Add, delete, totals, monthly, category breakdown |
| `FileUtil.java` | File read/write/update operations |
