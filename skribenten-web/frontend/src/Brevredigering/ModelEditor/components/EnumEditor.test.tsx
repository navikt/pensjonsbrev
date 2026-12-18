import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { FormProvider, useForm } from "react-hook-form";
import { expect, test } from "vitest";

import { EnumEditor } from "./EnumEditor";

function Form() {
  const form = useForm<{ valg: { kake?: string | null } }>({ defaultValues: { valg: {} } });

  return (
    <FormProvider {...form}>
      <EnumEditor
        fieldName="valg.kake"
        spec={{
          type: "enum",
          nullable: true,
          values: [
            { value: "RULLEKAKE", displayText: "Rullekake" },
            { value: "OSTEKAKE", displayText: "Ostekake" },
          ],
        }}
      />
      <button onClick={() => form.reset({ valg: {} })} type="button">
        Angre
      </button>
      <button onClick={() => form.reset({ valg: { kake: "RULLEKAKE" } })} type="button">
        Gjør om
      </button>
      <button onClick={() => form.reset({ valg: { kake: null } })} type="button">
        Nullstill
      </button>
    </FormProvider>
  );
}

test("restores and clears the radio selection when the form is reset", async () => {
  const user = userEvent.setup();
  render(<Form />);
  const radio = screen.getByRole<HTMLInputElement>("radio", { name: "Rullekake" });

  expect(radio.checked).toBe(false);
  await user.click(radio);
  expect(radio.checked).toBe(true);
  await user.click(screen.getByRole("button", { name: "Angre" }));
  expect(radio.checked).toBe(false);
  await user.click(screen.getByRole("button", { name: "Gjør om" }));
  expect(radio.checked).toBe(true);
  const otherRadio = screen.getByRole<HTMLInputElement>("radio", { name: "Ostekake" });
  await user.click(otherRadio);
  await user.click(screen.getByRole("button", { name: "Gjør om" }));
  expect(radio.checked).toBe(true);
  expect(otherRadio.checked).toBe(false);
  await user.click(screen.getByRole("button", { name: "Nullstill" }));
  expect(radio.checked).toBe(false);
});
