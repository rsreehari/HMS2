-- Create database and core tables
CREATE DATABASE IF NOT EXISTS hms CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE hms;

-- Users for login
CREATE TABLE IF NOT EXISTS users (
  id INT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(50) UNIQUE NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(30) NOT NULL DEFAULT 'receptionist'
);

-- Departments
CREATE TABLE IF NOT EXISTS departments (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) UNIQUE NOT NULL,
  description VARCHAR(255)
);

-- Employees (doctors, nurses, staff)
CREATE TABLE IF NOT EXISTS employees (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  role VARCHAR(50) NOT NULL,
  phone VARCHAR(20) UNIQUE,
  department_id INT,
  FOREIGN KEY (department_id) REFERENCES departments(id)
);

-- Rooms
CREATE TABLE IF NOT EXISTS rooms (
  id INT AUTO_INCREMENT PRIMARY KEY,
  room_number VARCHAR(20) UNIQUE NOT NULL,
  type VARCHAR(50) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'available'
);

-- Patients
CREATE TABLE IF NOT EXISTS patients (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  age INT,
  gender VARCHAR(10),
  phone VARCHAR(20) UNIQUE,
  address VARCHAR(255),
  admission_date DATETIME DEFAULT CURRENT_TIMESTAMP,
  discharge_date DATETIME,
  room_id INT,
  department_id INT,
  attending_employee_id INT,
  status VARCHAR(20) NOT NULL DEFAULT 'admitted',
  FOREIGN KEY (room_id) REFERENCES rooms(id),
  FOREIGN KEY (department_id) REFERENCES departments(id),
  FOREIGN KEY (attending_employee_id) REFERENCES employees(id)
);

-- Appointments
CREATE TABLE IF NOT EXISTS appointments (
  id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  employee_id INT NOT NULL,
  department_id INT,
  start_time DATETIME NOT NULL,
  end_time DATETIME NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'scheduled',
  notes VARCHAR(255),
  CONSTRAINT fk_appt_patient FOREIGN KEY (patient_id) REFERENCES patients(id)
    ON UPDATE CASCADE ON DELETE CASCADE,
  CONSTRAINT fk_appt_employee FOREIGN KEY (employee_id) REFERENCES employees(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT fk_appt_dept FOREIGN KEY (department_id) REFERENCES departments(id)
    ON UPDATE CASCADE ON DELETE SET NULL,
  CONSTRAINT chk_appt_status CHECK (status IN ('scheduled','completed','cancelled')),
  CONSTRAINT chk_appt_time CHECK (end_time > start_time)
);
CREATE INDEX idx_appt_doctor_time ON appointments(employee_id, start_time);
CREATE INDEX idx_appt_patient_time ON appointments(patient_id, start_time);

-- Billing
CREATE TABLE IF NOT EXISTS bills (
  id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  total DECIMAL(12,2) NOT NULL DEFAULT 0,
  status VARCHAR(20) NOT NULL DEFAULT 'draft',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  paid_at DATETIME,
  CONSTRAINT fk_bill_patient FOREIGN KEY (patient_id) REFERENCES patients(id)
    ON UPDATE CASCADE ON DELETE RESTRICT,
  CONSTRAINT chk_bill_status CHECK (status IN ('draft','issued','paid','void'))
);
CREATE INDEX idx_bill_patient ON bills(patient_id);

CREATE TABLE IF NOT EXISTS bill_items (
  id INT AUTO_INCREMENT PRIMARY KEY,
  bill_id INT NOT NULL,
  item_type VARCHAR(30) NOT NULL,
  description VARCHAR(255),
  qty DECIMAL(10,2) NOT NULL DEFAULT 1,
  unit_price DECIMAL(12,2) NOT NULL DEFAULT 0,
  amount DECIMAL(12,2) AS (ROUND(qty * unit_price, 2)) STORED,
  CONSTRAINT fk_bill_item_bill FOREIGN KEY (bill_id) REFERENCES bills(id)
    ON UPDATE CASCADE ON DELETE CASCADE
);
CREATE INDEX idx_billitem_bill ON bill_items(bill_id);

