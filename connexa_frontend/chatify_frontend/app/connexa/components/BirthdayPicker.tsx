
"use client";

import React, { useEffect, useRef, useState } from "react";

interface BirthdayPickerProps {
  value: string;
  onChange: (value: string) => void;
  disabled?: boolean;
}

const MONTHS = [
  "Tháng 1", "Tháng 2", "Tháng 3",
  "Tháng 4", "Tháng 5", "Tháng 6",
  "Tháng 7", "Tháng 8", "Tháng 9",
  "Tháng 10", "Tháng 11", "Tháng 12",
];

const WEEKDAYS = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"];

export default function BirthdayPicker({
  value,
  onChange,
  disabled = false,
}: BirthdayPickerProps) {
  const today = new Date();
  today.setHours(0, 0, 0, 0);

  const selectedDate = value ? new Date(value + "T00:00:00") : null;

  const [currentMonth, setCurrentMonth] = useState(
    selectedDate?.getMonth() ?? today.getMonth()
  );

  const [currentYear, setCurrentYear] = useState(
    selectedDate?.getFullYear() ?? today.getFullYear()
  );

  const [isOpen, setIsOpen] = useState(false);
  const [showYearPicker, setShowYearPicker] = useState(false);

  const pickerRef = useRef<HTMLDivElement>(null);

  const maxYear = today.getFullYear();
  const minYear = 1900;

  useEffect(() => {
    if (!isOpen) return;

    const handleClickOutside = (event: MouseEvent) => {
      if (
        pickerRef.current &&
        !pickerRef.current.contains(event.target as Node)
      ) {
        setIsOpen(false);
        setShowYearPicker(false);
      }
    };

    document.addEventListener("mousedown", handleClickOutside);

    return () =>
      document.removeEventListener("mousedown", handleClickOutside);
  }, [isOpen]);

  const formatDate = (date: Date) => {
    const day = String(date.getDate()).padStart(2, "0");
    const month = String(date.getMonth() + 1).padStart(2, "0");
    return `${day}/${month}/${date.getFullYear()}`;
  };

  const handleMonthChange = (direction: number) => {
    const date = new Date(currentYear, currentMonth + direction, 1);

    if (
      date.getFullYear() < minYear ||
      date > today
    ) return;

    setCurrentMonth(date.getMonth());
    setCurrentYear(date.getFullYear());
  };

  const daysInMonth = new Date(
    currentYear,
    currentMonth + 1,
    0
  ).getDate();

  // Chuyển Sunday = 0 thành Monday = 0
  const firstDay = (
    new Date(currentYear, currentMonth, 1).getDay() + 6
  ) % 7;

  const days = [
    ...Array(firstDay).fill(null),
    ...Array.from({ length: daysInMonth }, (_, i) => i + 1),
  ];

  const handleSelectDate = (day: number) => {
    const selected = new Date(currentYear, currentMonth, day);

    if (selected > today) return;

    const formatted = [
      currentYear,
      String(currentMonth + 1).padStart(2, "0"),
      String(day).padStart(2, "0"),
    ].join("-");

    onChange(formatted);
    setIsOpen(false);
  };

  const isFutureMonth =
    currentYear === today.getFullYear() &&
    currentMonth === today.getMonth();

  const isSameDay = (day: number) =>
    selectedDate?.getFullYear() === currentYear &&
    selectedDate?.getMonth() === currentMonth &&
    selectedDate?.getDate() === day;

  return (
    <div className="relative w-full" ref={pickerRef}>
      {/* Input hiển thị ngày sinh */}
      <button
        type="button"
        disabled={disabled}
        onClick={() => {
          if (!isOpen) {
            setCurrentMonth(
              selectedDate?.getMonth() ?? today.getMonth()
            );
            setCurrentYear(
              selectedDate?.getFullYear() ?? today.getFullYear()
            );
          }
          setIsOpen(!isOpen);
        }}
        className="flex w-full items-center justify-between rounded-xl border border-gray-200 bg-white px-4 py-3 text-left text-sm transition hover:border-sky-400 focus:border-sky-400 focus:outline-none focus:ring-2 focus:ring-sky-100 disabled:bg-gray-100"
      >
        <span className={value ? "text-gray-800" : "text-gray-400"}>
          {selectedDate && !isNaN(selectedDate.getTime())
            ? formatDate(selectedDate)
            : "Chọn ngày sinh của bạn"}
        </span>

        <i className="fas fa-calendar-alt text-sky-500 text-lg" />
      </button>

      {/* Calendar */}
      {isOpen && (
        <div className="absolute left-0 top-full z-[120] mt-2 w-full min-w-[280px] rounded-2xl border border-gray-100 bg-white p-4 shadow-2xl sm:p-5">
          {/* Header */}
          <div className="mb-5 flex items-center justify-between">
            <button
              type="button"
              onClick={() => handleMonthChange(-1)}
              disabled={currentYear === minYear && currentMonth === 0}
              className="flex h-9 w-9 items-center justify-center rounded-full text-gray-500 transition hover:bg-sky-50 hover:text-sky-600 disabled:opacity-30"
            >
              <i className="fas fa-chevron-left" />
            </button>

            <button
              type="button"
              onClick={() => setShowYearPicker(!showYearPicker)}
              className="rounded-lg px-3 py-2 font-bold text-gray-800 transition hover:bg-sky-50"
            >
              {MONTHS[currentMonth]} {currentYear}
              <i className="fas fa-chevron-down ml-2 text-xs text-sky-500" />
            </button>

            <button
              type="button"
              onClick={() => handleMonthChange(1)}
              disabled={isFutureMonth}
              className="flex h-9 w-9 items-center justify-center rounded-full text-gray-500 transition hover:bg-sky-50 hover:text-sky-600 disabled:opacity-30"
            >
              <i className="fas fa-chevron-right" />
            </button>
          </div>

          {/* Chọn tháng và năm */}
          {showYearPicker ? (
            <div className="space-y-3">
              <div className="grid grid-cols-3 gap-2">
                {MONTHS.map((month, index) => (
                  <button
                    key={month}
                    type="button"
                    onClick={() => {
                      setCurrentMonth(index);
                      setShowYearPicker(false);
                    }}
                    disabled={
                      currentYear === maxYear &&
                      index > today.getMonth()
                    }
                    className={`rounded-lg py-2 text-xs font-semibold transition ${
                      currentMonth === index
                        ? "bg-sky-500 text-white"
                        : "bg-gray-50 text-gray-600 hover:bg-sky-50"
                    } disabled:cursor-not-allowed disabled:opacity-30`}
                  >
                    {month}
                  </button>
                ))}
              </div>

              <select
                value={currentYear}
                onChange={(e) => setCurrentYear(Number(e.target.value))}
                className="w-full rounded-lg border border-gray-200 p-2 text-sm outline-none focus:border-sky-400"
              >
                {Array.from(
                  { length: maxYear - minYear + 1 },
                  (_, i) => maxYear - i
                ).map((year) => (
                  <option key={year} value={year}>
                    Năm {year}
                  </option>
                ))}
              </select>
            </div>
          ) : (
            <>
              {/* Weekdays */}
              <div className="mb-2 grid grid-cols-7">
                {WEEKDAYS.map((day) => (
                  <div
                    key={day}
                    className="py-2 text-center text-xs font-bold text-gray-400"
                  >
                    {day}
                  </div>
                ))}
              </div>

              {/* Days */}
              <div className="grid grid-cols-7 gap-y-1">
                {days.map((day, index) => {
                  if (!day) {
                    return <div key={`empty-${index}`} />;
                  }

                  const date = new Date(
                    currentYear,
                    currentMonth,
                    day
                  );

                  const isFuture = date > today;
                  const isSelected = isSameDay(day);

                  return (
                    <button
                      key={day}
                      type="button"
                      disabled={isFuture}
                      onClick={() => handleSelectDate(day)}
                      className={`mx-auto flex h-9 w-9 items-center justify-center rounded-full text-sm transition ${
                        isSelected
                          ? "bg-sky-500 font-bold text-white shadow-md"
                          : "text-gray-700 hover:bg-sky-100 hover:text-sky-600"
                      } disabled:cursor-not-allowed disabled:text-gray-200 disabled:hover:bg-transparent`}
                    >
                      {day}
                    </button>
                  );
                })}
              </div>
            </>
          )}

        </div>
      )}
    </div>
  );
}
