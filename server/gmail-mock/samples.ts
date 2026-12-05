// Made-up bank alert mails for the Gmail mock. Card numbers, VPAs and merchants are fake.
// The first paragraph is the alert; the rest is a typical footer whose words ("statement",
// "cashback", "OTP") would make the parser drop the whole mail if it read past the first paragraph.

export interface Sample {
  from: string;
  subject: string;
  body: string;
  hoursAgo: number;
}

const footer = (bank: string) =>
  `\n\nIf you did not do this transaction, call ${bank} PhoneBanking at once to block your card.\n\n` +
  `Never share your OTP, PIN or CVV with anyone. View your statement and cashback summary in the ${bank} app.\n` +
  `This is a system-generated mail. Please do not reply.`;

export const samples: Sample[] = [
  {
    from: "HDFC Bank InstaAlerts <alerts@hdfcbank.net>",
    subject: "You have done a UPI txn. Check details!",
    body: `Dear Customer, Rs.1,249.00 has been debited from your HDFC Bank RuPay Credit Card XX4321 to VPA swiggy@icici SWIGGY on 28-11-26. Your UPI transaction reference number is 633301234567.` + footer("HDFC Bank"),
    hoursAgo: 30,
  },
  {
    from: "Axis Bank Alerts <alerts@axisbank.com>",
    subject: "Transaction alert on your Axis Bank Credit Card",
    body: `INR 2,450.00 spent on Axis Bank Credit Card XX7788 at AMAZON PAY on 27-11-2026 19:42:11 IST. Avl Limit: INR 1,52,330.00.` + footer("Axis Bank"),
    hoursAgo: 54,
  },
  {
    from: "ICICI Bank <credit_cards@icicibank.com>",
    subject: "Refund credited to your ICICI Bank Credit Card",
    body: `Dear Customer, a refund of INR 399.00 from MYNTRA has been credited to your ICICI Bank Credit Card XX9012 on 26-Nov-26.` + footer("ICICI Bank"),
    hoursAgo: 80,
  },
  {
    from: "Kotak Mahindra Bank <bankalerts@kotak.com>",
    subject: "Your one-time password",
    body: `Your OTP for the transaction of Rs 5,000.00 at FLIPKART is 482913. Valid for 5 minutes. Do not share it with anyone.`,
    hoursAgo: 6,
  },
  {
    from: "SBI Card <customercare@sbicard.com>",
    subject: "Transaction alert on your SBI Card",
    body: `INR 1,899.00 spent on SBI Card ending 5521 at FLIPKART on 25-11-2026 20:05:43 IST.` + footer("SBI Card"),
    hoursAgo: 60,
  },
  {
    from: "Newsletter <offers@shop.example>",
    subject: "This week's deals",
    body: `Big savings on electronics this weekend. Shop now and save up to 40%.`,
    hoursAgo: 12,
  },
  {
    from: "HDFC Bank InstaAlerts <alerts@hdfcbank.net>",
    subject: "You have done a UPI txn. Check details!",
    body: `Dear Customer, Rs.310.00 has been debited from your HDFC Bank RuPay Credit Card XX4321 to VPA blinkit@hdfcbank BLINKIT on 01-09-26.` + footer("HDFC Bank"),
    hoursAgo: 24 * 90,
  },
];
