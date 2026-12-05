// Made-up bank alert mails for the Gmail mock. Card numbers, VPAs and merchants are fake.
// The first paragraph is the alert; the rest is a typical footer whose words ("statement",
// "cashback", "OTP") would make the parser drop the whole mail if it read past the first paragraph.

export interface Sample {
  from: string;
  subject: string;
  body: string;
  hoursAgo: number;
  /** Value of the Authentication-Results header; omitted means the mail carries none. */
  authResults?: string;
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
    authResults: "mx.google.com; dkim=pass header.i=@hdfcbank.net header.s=k1 header.d=hdfcbank.net; spf=pass smtp.mailfrom=alerts@hdfcbank.net; dmarc=pass header.from=hdfcbank.net",
  },
  {
    from: "Axis Bank Alerts <alerts@axisbank.com>",
    subject: "Transaction alert on your Axis Bank Credit Card",
    body: `INR 2,450.00 spent on Axis Bank Credit Card XX7788 at AMAZON PAY on 27-11-2026 19:42:11 IST. Avl Limit: INR 1,52,330.00.` + footer("Axis Bank"),
    hoursAgo: 54,
    authResults: "mx.google.com; dkim=pass header.i=@axisbank.com header.d=axisbank.com; spf=pass smtp.mailfrom=alerts@axisbank.com; dmarc=pass header.from=axisbank.com",
  },
  {
    from: "ICICI Bank <credit_cards@icicibank.com>",
    subject: "Refund credited to your ICICI Bank Credit Card",
    body: `Dear Customer, a refund of INR 399.00 from MYNTRA has been credited to your ICICI Bank Credit Card XX9012 on 26-Nov-26.` + footer("ICICI Bank"),
    hoursAgo: 80,
    authResults: "mx.google.com; dkim=pass header.i=@icicibank.com header.d=icicibank.com; spf=pass smtp.mailfrom=credit_cards@icicibank.com; dmarc=pass header.from=icicibank.com",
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
    authResults: "mx.google.com; dkim=pass header.i=@sbicard.com header.d=sbicard.com; spf=pass smtp.mailfrom=customercare@sbicard.com; dmarc=pass header.from=sbicard.com",
  },
  {
    // Forged: the From claims sbicard.com, but the mail was sent from elsewhere and nothing signed it for that domain.
    from: "SBI Card <customercare@sbicard.com>",
    subject: "Transaction alert on your SBI Card",
    body: `INR 4,999.00 spent on SBI Card ending 5521 at ELECTRONICS HUB on 26-11-2026 09:14:02 IST.` + footer("SBI Card"),
    hoursAgo: 40,
    authResults: "mx.google.com; dkim=fail header.i=@mail.example header.d=mail.example; spf=softfail smtp.mailfrom=bounce@mail.example; dmarc=fail header.from=sbicard.com",
  },
  {
    // Lookalike: DKIM really passes, but for sbicard.com.alerts-mail.example, which only contains the bank's domain.
    from: "SBI Card <alerts@sbicard.com.alerts-mail.example>",
    subject: "Transaction alert on your SBI Card",
    body: `INR 7,450.00 spent on SBI Card ending 5521 at GADGET WORLD on 26-11-2026 11:02:19 IST.` + footer("SBI Card"),
    hoursAgo: 38,
    authResults: "mx.google.com; dkim=pass header.i=@sbicard.com.alerts-mail.example header.d=sbicard.com.alerts-mail.example; spf=pass smtp.mailfrom=alerts@sbicard.com.alerts-mail.example; dmarc=pass header.from=sbicard.com.alerts-mail.example",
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
